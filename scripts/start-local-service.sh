#!/usr/bin/env bash
set -euo pipefail
repository_directory="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

if [[ $# -lt 1 || $# -gt 2 ]]; then
    echo "Usage: bash scripts/start-local-service.sh <service-name> [--packaged]" >&2
    exit 1
fi
service_name="$1"
launch_mode="${2:-}"
if [[ -n "$launch_mode" && "$launch_mode" != "--packaged" ]]; then
    echo "Unknown launch mode: $launch_mode" >&2
    exit 1
fi

database_container=""
case "$service_name" in
    configuration-server|api-gateway) module="platform/$service_name" ;;
    identity-service) database_container=mysql; password_variable=MYSQL_IDENTITY_SERVICE_PASSWORD ;;
    course-service) database_container=mysql; password_variable=MYSQL_COURSE_SERVICE_PASSWORD ;;
    content-service) database_container=mongodb; password_variable=MONGODB_CONTENT_SERVICE_PASSWORD ;;
    enrollment-assessment-service) database_container=mysql; password_variable=MYSQL_ENROLLMENT_ASSESSMENT_SERVICE_PASSWORD ;;
    review-service) database_container=mysql; password_variable=MYSQL_REVIEW_SERVICE_PASSWORD ;;
    notification-reporting-service) database_container=mysql; password_variable=MYSQL_NOTIFICATION_REPORTING_SERVICE_PASSWORD ;;
    *) echo "Unknown service: $service_name" >&2; exit 1 ;;
esac

if [[ -n "$database_container" ]]; then
    module="services/$service_name"
    if ! database_password="$(
        cd "$repository_directory/infrastructure/docker"
        docker compose exec -T "$database_container" printenv "$password_variable"
    )"; then
        echo "Start the Docker development environment first." >&2
        exit 1
    fi
    if [[ -z "$database_password" ]]; then
        echo "Missing database password: $password_variable" >&2
        exit 1
    fi
    export "$password_variable=$database_password"
    unset database_password
fi

if [[ "$service_name" != "configuration-server" ]] &&
   ! curl --fail --silent --show-error --max-time 5 http://127.0.0.1:8888/actuator/health >/dev/null; then
    echo "Start configuration-server first." >&2
    exit 1
fi

if [[ "$service_name" == "identity-service" ]]; then
    key_directory="$repository_directory/.local-development/authentication"
    if [[ ! -f "$key_directory/identity-private.pem" || ! -f "$key_directory/identity-public.pem" ]]; then
        echo "Run bash scripts/start-development-environment.sh to generate local keys." >&2
        exit 1
    fi
    if command -v cygpath >/dev/null 2>&1; then
        key_directory="$(cygpath -m "$key_directory")"
    fi
    export LMS_PRIVATE_KEY_PATH="$key_directory/identity-private.pem"
    export LMS_PUBLIC_KEY_PATH="$key_directory/identity-public.pem"
fi

cd "$repository_directory"
echo "Starting $service_name locally..."
if [[ "$launch_mode" == "--packaged" ]]; then
    jar="$module/target/$service_name-0.0.1-SNAPSHOT.jar"
    if [[ ! -f "$jar" ]]; then
        echo "Missing application JAR. Run bash ./mvnw clean install first." >&2
        exit 1
    fi
    exec java -Xms64m -Xmx512m -jar "$jar"
fi
exec bash ./mvnw -pl "$module" spring-boot:run
