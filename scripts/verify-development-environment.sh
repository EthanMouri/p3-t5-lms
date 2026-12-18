#!/usr/bin/env bash
set -euo pipefail
repository_directory="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$repository_directory"

bash scripts/verify-initial-database-data.sh
bash scripts/verify-local-microservices.sh
bash scripts/verify-local-api-gateway.sh

configuration="$(curl --fail --silent --show-error --max-time 15 http://127.0.0.1:8888/identity-service/default)"
if ! grep -Fq 'local-configuration-server' <<<"$configuration"; then
    echo "FAIL: Configuration server did not return the shared local settings." >&2
    exit 1
fi
echo "PASS: Configuration server serves shared settings."
for port in 8081 8082 8083 8084 8085 8086; do
    if ! curl --fail --silent --show-error --max-time 15 "http://127.0.0.1:$port/actuator/health/localKafka" |
        grep -Eq '"status"[[:space:]]*:[[:space:]]*"UP"'; then
        echo "FAIL: Service on port $port could not connect to Kafka." >&2
        exit 1
    fi
done
echo "PASS: All business services can reach Kafka from the host."
bash scripts/verify-local-kafka.sh
bash scripts/verify-local-authentication.sh
echo "All initial local infrastructure checks passed."
