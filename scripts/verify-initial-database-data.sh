#!/usr/bin/env bash
set -euo pipefail

repository_directory="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$repository_directory/infrastructure/docker"

failures=0
check_count() {
    local database="$1" table="$2" expected="$3" actual="$4"
    if [[ "$actual" == "$expected" ]]; then
        printf 'PASS  %-28s %-28s %s\n' "$database" "$table" "$actual"
    else
        printf 'FAIL  %-28s %-28s expected=%s actual=%s\n' "$database" "$table" "$expected" "$actual"
        failures=$((failures + 1))
    fi
}

check_mysql_count() {
    local password_variable="$1" username="$2" database="$3" table="$4" expected="$5" actual
    actual="$(docker compose exec -T mysql sh -c '
        MYSQL_PWD="$(printenv "$1")" mysql --user="$2" --database="$3" \
            --batch --skip-column-names --execute="$4"
    ' sh "$password_variable" "$username" "$database" "SELECT COUNT(*) FROM \`$table\`;")"
    check_count "$database" "$table" "$expected" "$actual"
}

check_mongodb_count() {
    local collection="$1" expected="$2" actual
    actual="$(docker compose exec -T mongodb sh -c '
        mongosh --quiet --host 127.0.0.1 --username content_service \
            --password "$MONGODB_CONTENT_SERVICE_PASSWORD" \
            --authenticationDatabase content_db \
            --eval "$1"
    ' sh "db.getSiblingDB(\"content_db\").getCollection(\"$collection\").countDocuments({})")"
    check_count content_db "$collection" "$expected" "$actual"
}

printf 'Checking the initial development data using each service account...\n'
check_mysql_count MYSQL_IDENTITY_SERVICE_PASSWORD identity_service identity_db users 100
check_mysql_count MYSQL_COURSE_SERVICE_PASSWORD course_service course_db classes 25
check_mysql_count MYSQL_ENROLLMENT_ASSESSMENT_SERVICE_PASSWORD enrollment_assessment_service enrollment_assessment_db student_classes 559
check_mysql_count MYSQL_ENROLLMENT_ASSESSMENT_SERVICE_PASSWORD enrollment_assessment_service enrollment_assessment_db assessments 563
check_mysql_count MYSQL_ENROLLMENT_ASSESSMENT_SERVICE_PASSWORD enrollment_assessment_service enrollment_assessment_db grades 1271
check_mysql_count MYSQL_ENROLLMENT_ASSESSMENT_SERVICE_PASSWORD enrollment_assessment_service enrollment_assessment_db assessment_questions 4039
check_mysql_count MYSQL_ENROLLMENT_ASSESSMENT_SERVICE_PASSWORD enrollment_assessment_service enrollment_assessment_db assessment_options 10367
check_mysql_count MYSQL_ENROLLMENT_ASSESSMENT_SERVICE_PASSWORD enrollment_assessment_service enrollment_assessment_db assessment_grade_events 1405
check_mysql_count MYSQL_ENROLLMENT_ASSESSMENT_SERVICE_PASSWORD enrollment_assessment_service enrollment_assessment_db assessment_content 563
check_mysql_count MYSQL_ENROLLMENT_ASSESSMENT_SERVICE_PASSWORD enrollment_assessment_service enrollment_assessment_db assessment_attempts 1405
check_mysql_count MYSQL_REVIEW_SERVICE_PASSWORD review_service review_db reviews_from_students 271
check_mysql_count MYSQL_NOTIFICATION_REPORTING_SERVICE_PASSWORD notification_reporting_service notification_reporting_db notifications 1597
check_mysql_count MYSQL_NOTIFICATION_REPORTING_SERVICE_PASSWORD notification_reporting_service notification_reporting_db notification_recipients 2606
check_mongodb_count course_modules 283
check_mongodb_count module_items 1990
check_mongodb_count lesson_completion 2954
check_mongodb_count course_references 25
check_mongodb_count lessons_mongo 1427

if [[ "$failures" -ne 0 ]]; then
    printf '\nVerification failed: %s record-count mismatch(es).\n' "$failures" >&2
    exit 1
fi
printf '\nAll initial development data counts match.\n'
