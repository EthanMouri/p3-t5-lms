#!/usr/bin/env bash
set -euo pipefail

failures=0
check_service() {
    local service_name="$1" port="$2" database_component="$3" response database_response
    if response="$(curl --fail --silent --show-error --max-time 15 "http://127.0.0.1:$port/actuator/health")" &&
       database_response="$(curl --fail --silent --show-error --max-time 15 "http://127.0.0.1:$port/actuator/health/$database_component")" &&
       printf '%s' "$database_response" | grep -Eq '"status"[[:space:]]*:[[:space:]]*"UP"'; then
        printf 'PASS  %-34s %s: %s\n' "$service_name" "$database_component" "$database_response"
    else
        printf 'FAIL  %-34s port %s or database connection is not healthy\n' "$service_name" "$port" >&2
        failures=$((failures + 1))
    fi
}
check_service identity-service 8081 db
check_service course-service 8082 db
check_service content-service 8083 mongo
check_service enrollment-assessment-service 8084 db
check_service review-service 8085 db
check_service notification-reporting-service 8086 db

if [[ "$failures" -ne 0 ]]; then
    printf 'Failed service checks: %s\n' "$failures" >&2
    exit 1
fi
echo "All six local microservices are healthy."
