#!/usr/bin/env bash
# Complete six-business-service verification; never drop development volumes or push files.
set -euo pipefail
root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$root"
fail() { printf '%s\n' "$*" >&2; exit 1; }
for tool in docker java python3 curl node npm; do command -v "$tool" >/dev/null || fail "Missing $tool"; done
java -version 2>&1 | grep -Eq 'version "25([."-]|$)' || fail "Select Java 25 first."
[[ -f infrastructure/docker/.env ]] || fail "Complete the existing development .env first."
for port in 8080 8081 8082 8083 8084 8085 8086 8888; do
  if curl -s --max-time 2 "http://127.0.0.1:$port/actuator/health" >/dev/null 2>&1; then
    fail "Stop your running Spring Boot applications before testing (port $port)."
  fi
done
logdir="$root/.local-development/final-integration-verification"
mkdir -p "$logdir"
rm -f "$logdir/coverage-summary.txt" "$logdir/coverage-details.txt"
mysql_name="lms-final-verification-$(date +%s)-$$"
started=false
launcher_pid=""
cleanup() {
  status=$?
  trap - EXIT INT TERM
  if [[ -n "$launcher_pid" ]]; then kill "$launcher_pid" 2>/dev/null || true; wait "$launcher_pid" 2>/dev/null || true; fi
  if [[ "$started" == true ]]; then docker rm -f -v "$mysql_name" >/dev/null 2>&1 || true; fi
  if ((status!=0)); then
    echo "Verification did NOT pass. Source remains installed for inspection. Nothing committed, pushed or merged."
    echo "See .local-development/final-integration-verification/coverage-summary.txt and maven.log."
  fi
  exit "$status"
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM
bash scripts/start-development-environment.sh
compose() { (cd infrastructure/docker && docker compose "$@"); }
export MONGODB_CONTENT_SERVICE_PASSWORD="$(compose exec -T mongodb printenv MONGODB_CONTENT_SERVICE_PASSWORD)"
[[ -n "$MONGODB_CONTENT_SERVICE_PASSWORD" ]] || fail "Content database password missing."
compose exec -T mongodb /usr/local/bin/check-content-mongodb-health.sh >/dev/null || fail "MongoDB replica set not healthy."
if [[ ! -d frontend/node_modules ]]; then (cd frontend && npm ci); fi

# Isolated MySQL schema: course and enrollment write tests can never alter your normal database.
secret() { python3 -c 'import secrets; print(secrets.token_hex(24))'; }
test_root="$(secret)"
export COURSE_TEST_DATABASE_PASSWORD="$(secret)"
export ENROLLMENT_TEST_DATABASE_PASSWORD="$(secret)"
docker run -d --rm --name "$mysql_name" --publish 127.0.0.1::3306 -e "MYSQL_ROOT_PASSWORD=$test_root" mysql:8.4 >/dev/null
started=true
ready=false
for attempt in $(seq 1 90); do
    if docker exec -e "MYSQL_PWD=$test_root" "$mysql_name" mysql --protocol=TCP --host=127.0.0.1 --user=root --execute='SELECT 1' >/dev/null 2>&1; then ready=true; break; fi
    sleep 2
done
[[ "$ready" == true ]] || fail "Disposable MySQL did not become ready."
mysql_root() { docker exec -i -e "MYSQL_PWD=$test_root" "$mysql_name" mysql --protocol=socket --user=root; }
mysql_root <<SQL
CREATE DATABASE course_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE enrollment_assessment_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'course_service'@'%' IDENTIFIED BY '$COURSE_TEST_DATABASE_PASSWORD';
CREATE USER 'enrollment_assessment_service'@'%' IDENTIFIED BY '$ENROLLMENT_TEST_DATABASE_PASSWORD';
GRANT ALL PRIVILEGES ON course_db.* TO 'course_service'@'%';
GRANT ALL PRIVILEGES ON enrollment_assessment_db.* TO 'enrollment_assessment_service'@'%';
SQL
for service in course enrollment-assessment; do
    mysql_root < "infrastructure/mysql/$service-database/create-$service-tables.sql"
    mysql_root < "infrastructure/mysql/$service-database/$service-development-data.sql"
done
mysql_port="$(docker port "$mysql_name" 3306/tcp | awk -F: 'NR==1 {print $NF}')"
[[ "$mysql_port" =~ ^[0-9]+$ ]] || fail "Unable to determine isolated MySQL port."
export COURSE_TEST_DATABASE_URL="jdbc:mysql://127.0.0.1:$mysql_port/course_db"
export ENROLLMENT_TEST_DATABASE_URL="jdbc:mysql://127.0.0.1:$mysql_port/enrollment_assessment_db"
export RUN_COURSE_DATABASE_TESTS=true RUN_ENROLLMENT_DATABASE_TESTS=true RUN_CONTENT_DATABASE_TESTS=true RUN_CONTENT_KAFKA_TESTS=true RUN_CONTENT_FRONTEND_TESTS=true
profiles=identity-coverage-verification,course-coverage-verification,content-coverage-verification,enrollment-assessment-coverage-verification,review-coverage-verification,notification-reporting-coverage-verification
maven_status=0
echo "Running all active backend modules and all six JaCoCo line/branch gates..."
bash ./mvnw -fae -P"$profiles" clean verify 2>&1 | tee "$logdir/maven.log" || maven_status=$?
coverage_status=0
python3 - "$logdir" <<'PY' || coverage_status=$?
from pathlib import Path
import sys,xml.etree.ElementTree as ET
out=Path(sys.argv[1]); summary=[]; details=[]; ok=True
for service in ('identity','course','content','enrollment-assessment','review','notification-reporting'):
    folder=Path('services')/(service+'-service')/'target'
    reports=list((folder/'surefire-reports').glob('TEST-*.xml'))
    sums={key:0 for key in ('tests','failures','errors','skipped')}
    for file in reports:
        root=ET.parse(file).getroot()
        for key in sums:sums[key]+=int(root.get(key,'0'))
    valid=bool(reports) and sums['tests']>0 and all(sums[k]==0 for k in ('failures','errors','skipped'))
    summary.append(f"{'PASS' if valid else 'FAIL'} {service}: "+', '.join(f'{k}={v}' for k,v in sums.items()))
    ok &= valid
    xml=folder/'site/jacoco/jacoco.xml'
    if not xml.exists():
        summary.append(f'FAIL {service}: JaCoCo report missing');ok=False;continue
    report=ET.parse(xml).getroot()
    for kind in ('LINE','BRANCH'):
        c=report.find(f"counter[@type='{kind}']")
        hit=int(c.get('covered')) if c is not None else 0
        miss=int(c.get('missed')) if c is not None else 0
        ratio=hit/(hit+miss) if hit+miss else 0
        passed=ratio>=.95
        summary.append(f"{'PASS' if passed else 'FAIL'} {service} {kind}: {ratio:.2%} ({hit}/{hit+miss}) (required 95%)")
        ok &= passed
    for pkg in report.findall('package'):
        for src in pkg.findall('sourcefile'):
            missed=[l.get('nr') for l in src.findall('line') if int(l.get('mi','0')) and not int(l.get('ci','0'))]
            branches=[f"{l.get('nr')} ({l.get('mb')} missed/{int(l.get('mb','0'))+int(l.get('cb','0'))} total)" for l in src.findall('line') if int(l.get('mb','0'))]
            if missed or branches:
                details.extend([f'{service}: {pkg.get("name")}/{src.get("name")}',f"  Missed lines: {', '.join(missed) or 'none'}",f"  Missed branches: {', '.join(branches) or 'none'}"])
text='\n'.join(summary)+'\n'
print(text,end='')
(out/'coverage-summary.txt').write_text(text)
(out/'coverage-details.txt').write_text('\n'.join(details)+'\n')
sys.exit(0 if ok else 1)
PY
frontend_status=0
(cd frontend && npm test && npm run build) 2>&1 | tee "$logdir/frontend.log" || frontend_status=$?
if ((maven_status || coverage_status || frontend_status)); then
    fail "One or more test/coverage/build gates failed. Review the logs before merging."
fi
echo "All six business-service coverage thresholds and frontend build passed."
# Use real current local data for authenticated reads. No seeded course changes.
bash scripts/start-local-applications.sh >"$logdir/live-startup.log" 2>&1 &
launcher_pid="$!"
ready=false
for attempt in $(seq 1 150); do
    kill -0 "$launcher_pid" 2>/dev/null || fail "Local startup failed; see $logdir/live-startup.log."
    if grep -q 'All eight Spring Boot applications are healthy' "$logdir/live-startup.log"; then ready=true;break;fi
    sleep 2
done
[[ "$ready" == true ]] || fail "Local startup checks timed out; inspect $logdir/live-startup.log."
bash scripts/verify-final-live.sh 2>&1 | tee "$logdir/live-verification.log"
echo "PASS: six business services, frontend build, real gateway integration reads and coverage gates."
echo "Verification Spring processes and the disposable MySQL container will stop automatically. Development Docker data remains."
