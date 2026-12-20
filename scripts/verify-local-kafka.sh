#!/usr/bin/env bash
set -euo pipefail
repository_directory="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$repository_directory/infrastructure/docker"
export MSYS_NO_PATHCONV=1
kafka_command() {
    local command_name="$1"
    shift
    docker compose exec -T kafka "/opt/kafka/bin/$command_name.sh" --bootstrap-server kafka:29092 "$@"
}
topics=(
    lms.saga.enrollment.commands lms.saga.enrollment.replies lms.enrollment.events
    lms.course.events lms.content.events lms.assessment.events lms.review.events lms.identity.events lms.notification.events
)
existing_topics="$(kafka_command kafka-topics --list)"
for topic in "${topics[@]}"; do
    for topic_name in "$topic" "$topic.DLT"; do
        if ! grep -Fxq "$topic_name" <<<"$existing_topics"; then
            echo "FAIL: Missing Kafka topic $topic_name" >&2
            exit 1
        fi
    done
done
echo "PASS: All 18 application and dead-letter topics exist."
# Use a temporary topic, so no dummy events are written to application topics.
verification_topic="lms.development.verification-$(date +%s)-$$-$RANDOM"
cleanup() { kafka_command kafka-topics --delete --topic "$verification_topic" >/dev/null 2>&1 || true; }
trap cleanup EXIT
kafka_command kafka-topics --create --topic "$verification_topic" --partitions 1 --replication-factor 1 >/dev/null
marker="local-kafka-verification-$verification_topic"
printf '%s\n' "$marker" | kafka_command kafka-console-producer --topic "$verification_topic"
received="$(kafka_command kafka-console-consumer --topic "$verification_topic" --from-beginning --max-messages 1 --timeout-ms 20000)"
if [[ "$received" != "$marker" ]]; then
    echo "FAIL: Kafka produced and received messages did not match." >&2
    exit 1
fi
echo "PASS: Kafka produced and consumed a message."
