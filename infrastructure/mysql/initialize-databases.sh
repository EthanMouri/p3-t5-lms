#!/bin/bash

(
    set -euo pipefail

    create_service_database() {
        local database_name="$1"
        local database_username="$2"
        local database_password="$3"

        # Require a non-empty password.
        if [[ -z "$database_password" ]]; then
            echo "Missing password for $database_username"
            exit 1
        fi

        # Escape single quotes for safe use in SQL.
        local escaped_database_password="${database_password//\'/\'\'}"

        # Escape underscores so MySQL grants access to the exact database name.
        local database_permission_name="${database_name//_/\\_}"

        MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql \
            --protocol=socket \
            --user=root <<SQL
CREATE DATABASE IF NOT EXISTS \`$database_name\`
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

SET @original_sql_mode = @@SESSION.sql_mode;
SET SESSION sql_mode = 'NO_BACKSLASH_ESCAPES';

CREATE USER IF NOT EXISTS '$database_username'@'%'
    IDENTIFIED BY '$escaped_database_password';

SET SESSION sql_mode = @original_sql_mode;

GRANT ALL PRIVILEGES ON \`$database_permission_name\`.*
    TO '$database_username'@'%';
SQL

        echo "Created database: $database_name"
    }

    create_service_database \
        identity_db \
        identity_service \
        "$MYSQL_IDENTITY_SERVICE_PASSWORD"

    create_service_database \
        course_db \
        course_service \
        "$MYSQL_COURSE_SERVICE_PASSWORD"

    create_service_database \
        enrollment_assessment_db \
        enrollment_assessment_service \
        "$MYSQL_ENROLLMENT_ASSESSMENT_SERVICE_PASSWORD"

    create_service_database \
        review_db \
        review_service \
        "$MYSQL_REVIEW_SERVICE_PASSWORD"

    create_service_database \
        notification_reporting_db \
        notification_reporting_service \
        "$MYSQL_NOTIFICATION_REPORTING_SERVICE_PASSWORD"

    echo "All five MySQL service databases have been initialized."
)