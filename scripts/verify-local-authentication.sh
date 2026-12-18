#!/usr/bin/env bash
set -euo pipefail
repository_directory="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$repository_directory"
key_directory="$repository_directory/.local-development/authentication"
student_token="$(java scripts/DevelopmentAuthentication.java token "$key_directory" STUDENT)"
admin_token="$(java scripts/DevelopmentAuthentication.java token "$key_directory" ADMIN)"
check_status() {
    local expected="$1" description="$2" status
    shift 2
    status="$(curl --silent --show-error --max-time 15 --output /dev/null --write-out '%{http_code}' "$@")"
    if [[ "$status" != "$expected" ]]; then
        printf 'FAIL: %s (expected %s, received %s)\n' "$description" "$expected" "$status" >&2
        exit 1
    fi
    printf 'PASS: %s (%s)\n' "$description" "$status"
}
names=(identity-service course-service content-service enrollment-assessment-service review-service notification-reporting-service)
ports=(8081 8082 8083 8084 8085 8086)
for i in "${!names[@]}"; do
    name="${names[$i]}"
    direct="http://127.0.0.1:${ports[$i]}/development/authentication"
    forwarded="http://127.0.0.1:8080/development/authentication/$name"
    check_status 401 "$name direct, missing token" "$direct"
    check_status 401 "$name gateway, missing token" "$forwarded"
    check_status 200 "$name direct, valid JWT" -H "Authorization: Bearer $student_token" "$direct"
    check_status 200 "$name gateway, valid JWT" -H "Authorization: Bearer $student_token" "$forwarded"
    check_status 200 "$name gateway, existing access_token cookie" -H "Cookie: access_token=$student_token" "$forwarded"
    check_status 403 "$name student denied admin route" -H "Authorization: Bearer $student_token" "$forwarded/admin"
    check_status 200 "$name admin allowed" -H "Authorization: Bearer $admin_token" "$forwarded/admin"
done
check_status 401 "Gateway rejects invalid signature" -H "Authorization: Bearer ${student_token%.*}.AA" http://127.0.0.1:8080/development/authentication/identity-service
check_status 401 "Gateway rejects malformed token" -H 'Authorization: Bearer invalid-token' http://127.0.0.1:8080/development/authentication/identity-service
check_status 403 "Gateway rejects cross-origin cookie POST" -X POST -H "Cookie: access_token=$student_token" -H 'Origin: https://untrusted.example' http://127.0.0.1:8080/development/authentication/identity-service
check_status 403 "Identity rejects missing-origin cookie POST" -X POST -H "Cookie: access_token=$student_token" http://127.0.0.1:8081/development/authentication
check_status 200 "Trusted local frontend cookie POST succeeds" -X POST -H "Cookie: access_token=$student_token" -H 'Origin: http://localhost:5173' http://127.0.0.1:8080/development/authentication/identity-service
unset student_token admin_token
echo "Local JWT, role and browser-origin verification passed."
