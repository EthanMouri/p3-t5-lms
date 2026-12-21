#!/usr/bin/env bash
set -euo pipefail
repository_directory="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$repository_directory/infrastructure/docker"
export MSYS_NO_PATHCONV=1
topics=(
    lms.saga.enrollment.commands
    lms.saga.enrollment.replies
    lms.enrollment.events
    lms.course.events
    lms.content.events
    lms.assessment.events
    lms.review.events
    lms.identity.events
    lms.notification.events
)
for topic in "${topics[@]}"; do
    for topic_name in "$topic" "$topic.DLT"; do
        docker compose exec -T kafka /opt/kafka/bin/kafka-topics.sh             --bootstrap-server kafka:29092 --create --if-not-exists             --topic "$topic_name" --partitions 3 --replication-factor 1
    done
done
echo "Kafka development topics are ready."
