#!/usr/bin/env bash
set -euo pipefail
repository_directory="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$repository_directory"
log_directory="$repository_directory/.local-development/logs"
mkdir -p "$log_directory"
pids=()
cleanup() {
    trap - EXIT INT TERM
    for pid in "${pids[@]}"; do
        kill "$pid" 2>/dev/null || true
    done
    for pid in "${pids[@]}"; do
        wait "$pid" 2>/dev/null || true
    done
    echo "Stopped the Spring Boot processes started by this script. Docker remains running."
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

application_names=(configuration-server identity-service course-service content-service enrollment-assessment-service review-service notification-reporting-service api-gateway)
application_ports=(8888 8081 8082 8083 8084 8085 8086 8080)
for i in "${!application_names[@]}"; do
    if curl --silent --max-time 1 "http://127.0.0.1:${application_ports[$i]}/actuator/health" >/dev/null; then
        echo "Port ${application_ports[$i]} already has a running application. Stop it first." >&2
        exit 1
    fi
done

start_application() {
    local name="$1"
    bash scripts/start-local-service.sh "$name" --packaged >"$log_directory/$name.log" 2>&1 &
    pids+=("$!")
    echo "Starting $name (log: .local-development/logs/$name.log)"
}
wait_for_health() {
    local name="$1" port="$2" pid="$3"
    local attempt
    for attempt in $(seq 1 90); do
        if ! kill -0 "$pid" 2>/dev/null; then
            echo "$name exited; inspect .local-development/logs/$name.log" >&2
            tail -n 25 "$log_directory/$name.log" >&2
            return 1
        fi
        if curl --fail --silent --max-time 3 "http://127.0.0.1:$port/actuator/health" >/dev/null; then
            echo "$name is healthy."
            return 0
        fi
        sleep 2
    done
    echo "$name did not become healthy; inspect .local-development/logs/$name.log" >&2
    return 1
}

start_application configuration-server
wait_for_health configuration-server 8888 "${pids[0]}"
start_application identity-service
wait_for_health identity-service 8081 "${pids[1]}"
for i in 2 3 4 5 6 7; do
    start_application "${application_names[$i]}"
done
for i in 2 3 4 5 6 7; do
    wait_for_health "${application_names[$i]}" "${application_ports[$i]}" "${pids[$i]}"
done
echo "All eight Spring Boot applications are healthy. Keep this terminal running; Ctrl+C stops them."
# Monitor exactly the processes launched by this script.
while true; do
    for i in "${!pids[@]}"; do
        if ! kill -0 "${pids[$i]}" 2>/dev/null; then
            echo "${application_names[$i]} exited; inspect its log." >&2
            exit 1
        fi
    done
    sleep 2
done
