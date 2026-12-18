FROM mysql:8.4

COPY --chmod=0644 initialize-databases.sh /docker-entrypoint-initdb.d/01-initialize-databases.sh
COPY --chmod=0644 identity-database/create-identity-tables.sql /docker-entrypoint-initdb.d/02-create-identity-tables.sql
COPY --chmod=0644 course-database/create-course-tables.sql /docker-entrypoint-initdb.d/03-create-course-tables.sql
COPY --chmod=0644 enrollment-assessment-database/create-enrollment-assessment-tables.sql /docker-entrypoint-initdb.d/04-create-enrollment-assessment-tables.sql
COPY --chmod=0644 review-database/create-review-tables.sql /docker-entrypoint-initdb.d/05-create-review-tables.sql
COPY --chmod=0644 notification-reporting-database/create-notification-reporting-tables.sql /docker-entrypoint-initdb.d/06-create-notification-reporting-tables.sql
COPY --chmod=0644 identity-database/identity-development-data.sql /docker-entrypoint-initdb.d/07-load-identity-development-data.sql
COPY --chmod=0644 course-database/course-development-data.sql /docker-entrypoint-initdb.d/08-load-course-development-data.sql
COPY --chmod=0644 enrollment-assessment-database/enrollment-assessment-development-data.sql /docker-entrypoint-initdb.d/09-load-enrollment-assessment-development-data.sql
COPY --chmod=0644 review-database/review-development-data.sql /docker-entrypoint-initdb.d/10-load-review-development-data.sql
COPY --chmod=0644 notification-reporting-database/notification-reporting-development-data.sql /docker-entrypoint-initdb.d/11-load-notification-reporting-development-data.sql
