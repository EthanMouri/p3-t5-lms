#!/usr/bin/env bash
set -euo pipefail

gateway_address="http://127.0.0.1:8080"
failures=0

if ! curl --fail --silent --show-error --max-time 15 "$gateway_address/actuator/health" >/dev/null; then
    echo "FAIL: API Gateway is not running or is unhealthy." >&2
    exit 1
fi
echo "PASS  api-gateway"

for service_name in identity-service course-service content-service enrollment-assessment-service review-service notification-reporting-service; do
    if response="$(curl --fail --silent --show-error --max-time 15 "$gateway_address/development/health/$service_name")" &&
       printf '%s' "$response" | grep -Eq '"status"[[:space:]]*:[[:space:]]*"UP"'; then
        printf 'PASS  %-34s forwarded through API Gateway\n' "$service_name"
    else
        printf 'FAIL  %-34s gateway route or service health\n' "$service_name" >&2
        failures=$((failures + 1))
    fi
done

if [[ "$failures" -ne 0 ]]; then
    printf 'Failed forwarding checks: %s\n' "$failures" >&2
    exit 1
fi
echo "All six services are reachable through the local API Gateway."
