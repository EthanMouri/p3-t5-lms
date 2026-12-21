# Project 3 — Learning Management System

Team 5: Sam Kauffman, Taylor Brannon, Nicholas Castelluzzo, Ethan Mouri, Krishna Shivkumar, Ryan Chan.

A local microservices migration of Project 2. Each teammate runs their own independent environment; no cloud account or paid hosting is required. The original frontend structure is retained. Business logic is migrated by the six service owners.

## Prerequisites

- Git and a GitHub account with access to this repository.
- JDK 25 (check with java -version).
- Docker Desktop or Docker Engine with Docker Compose v2. Allocate sufficient memory for MySQL, MongoDB and Kafka; 16 GB system RAM is recommended when running the entire stack.
- Node.js and npm compatible with the original frontend lockfile. Use the same Node version your team used in Project 2.
- Bash and curl (macOS/Linux terminal or Git Bash on Windows). All commands below use Bash.
- Maven 3.10.1 is supplied by the Maven Wrapper; no separate Maven installation is required.

## First-time installation and verification

### 1. Clone the repository

    git clone https://github.com/EthanMouri/p3-t5-lms.git
    cd p3-t5-lms

If you already cloned the repository, use your existing local working copy on the appropriate branch.

### 2. Start the Docker dependencies

Start Docker first. From the repository root:

    bash scripts/start-development-environment.sh

On the first run, this creates infrastructure/docker/.env with blank database password variables and exits. Open that file and enter your own nonempty passwords for all eight variables. Do not copy another teammate's passwords. The .env file is ignored by Git.

Run the same command again:

    bash scripts/start-development-environment.sh

This builds and starts MySQL and MongoDB, creates the six databases/service accounts and loads their development data on empty volumes, starts Kafka, creates the 16 application/dead-letter topics, and generates a local RSA signing key pair. Existing Docker volumes and key files are retained on normal subsequent startups.

### 3. Build the local Java applications

From the repository root:

    bash ./mvnw clean install

This builds the parent, the shared-service-configuration library and eight independently runnable Spring Boot applications. It installs the shared library into your local Maven repository so individual services can be developed independently. The legacy Project 2 backend is not built by this command.

### 4. Start the Spring Boot applications

From the repository root:

    bash scripts/start-local-applications.sh

Keep this terminal running. The script starts the configuration server first, then identity, then the remaining services and API gateway. Logs are in .local-development/logs/. Press Ctrl+C in this terminal to stop only the Spring Boot processes this script started.

Expected final startup message:

    All eight Spring Boot applications are healthy. Keep this terminal running; Ctrl+C stops them.

### 5. Verify the fresh installation

Open a second terminal at the repository root:

    bash scripts/verify-development-environment.sh

This checks the 18 original database record counts, all six service/database connections, gateway forwarding, configuration server, all Kafka topics, Kafka connectivity from the local Java applications, actual Kafka message production and consumption, JWT verification, admin role enforcement, cookie authentication and local-origin protection. It creates only short-lived synthetic JWTs and a temporary Kafka test topic; no real user is logged in or created by the verification.

Expected final message:

    All initial local infrastructure checks passed.

The exact seed counts are expected only in a fresh environment. Later business logic may legitimately modify those counts.

### 6. Start the frontend

In a third terminal, from the repository root:

    cd frontend
    npm ci
    VITE_USE_MOCK=false VITE_API_URL=/api npm run dev -- --strictPort

Open http://localhost:5173. The existing Vite proxy forwards /api requests to the local API Gateway on port 8080. No frontend component restructuring is needed.

At the foundation stage, the original UI can load, but login, registration, course pages and other business APIs will not work until their owners migrate the controllers and logic. This is expected, not an infrastructure failure.

## Local applications and dependencies

| Application | Port | Database |
| --- | ---: | --- |
| API Gateway | 8080 | None |
| Identity Service | 8081 | identity_db |
| Course Service | 8082 | course_db |
| Content Service | 8083 | content_db (MongoDB) |
| Enrollment and Assessment Service | 8084 | enrollment_assessment_db |
| Review Service | 8085 | review_db |
| Notification and Reporting Service | 8086 | notification_reporting_db |
| Configuration Server | 8888 | None |
| MySQL (Docker) | 3307 | Five independently owned databases |
| MongoDB (Docker) | 27019 | Content database |
| Apache Kafka (Docker) | 9092 | Local message broker |
| Vite frontend | 5173 | None |

The Spring Boot applications run directly on your computer, not in Docker. The Docker containers are shared local infrastructure, not shared remote databases.

Java 25, Spring Boot 4.1.3, Maven 3.10.1, Spring Cloud 2025.1.5, MySQL 8.4, MongoDB 8.0 and Apache Kafka 4.1.2 are pinned by the shared configuration.

## Daily development

Docker volumes retain data between sessions. Normally there is no reason to delete them or regenerate keys.

Start Docker and run from the repository root:

    bash scripts/start-development-environment.sh
    bash ./mvnw clean install

Run the whole stack with bash scripts/start-local-applications.sh, or run only the applications required for your task:

    bash scripts/start-local-service.sh configuration-server

Keep that terminal open. In another terminal, start your own service, for example:

    bash scripts/start-local-service.sh content-service

Substitute identity-service, course-service, enrollment-assessment-service, review-service or notification-reporting-service as appropriate. Start identity-service for any authenticated calls, and api-gateway when testing via the frontend. Each command runs the service locally using Maven, with the database password read from the running Docker container. It does not print passwords or create another secrets file.

For IDE debugging, import the root Maven project, select JDK 25, and run the chosen service's main class after starting Docker and the configuration server. Provide that service's database password as its corresponding environment variable (the names in infrastructure/docker/.env.example). For identity, also set LMS_PRIVATE_KEY_PATH and LMS_PUBLIC_KEY_PATH to the absolute paths of .local-development/authentication/identity-private.pem and identity-public.pem. Do not commit a launch configuration containing actual secrets. Rebuild the shared library with bash ./mvnw clean install when it changes.

Never run the old Project 2 monolith alongside the gateway on port 8080. Stop an individual Spring Boot application with Ctrl+C in its own terminal. Stop the local Docker dependencies without deleting data:

    cd infrastructure/docker
    docker compose down
    cd ../..

## Service ownership and shared conventions

- Each service has its own Maven module, main class, configuration, database credentials and REST API. Do not import another service's business classes or query its database.
- The parent POM pins dependencies. The shared-service-configuration module contains shared authentication and Kafka health diagnostics only, not domain models or business logic.
- Spring Boot does not reseed existing databases. The course, review, notifications and enrollment/assessment services run versioned Flyway migrations on startup. Coordinate schema changes and keep existing volumes.
- The configuration server uses a classpath-based native repository under platform/configuration-server/src/main/resources/configuration. It serves only non-secret shared settings. Clients require that it is running. Rebuild and restart the config server after changing those settings, and restart clients to pick them up.
- The gateway preserves the original API paths. Specific routes for enrolled courses, assessments, content, reviews and admin functions take precedence over general course routes. Inspect read-only routing with curl http://localhost:8080/actuator/gateway/routes. The original frontend's /api/curricula reference had no matching Project 2 backend controller and is not implemented by this foundation.
- The eight Kafka application topics and matching .DLT topics are named in infrastructure/kafka/create-development-topics.sh (three partitions, replication factor one). Keep the established spellings, including enrollment in those topic names. The local broker uses KRaft with no ZooKeeper. Use the shared string serializers for JSON event envelopes. Service-owned outboxes relay Kafka events. Enrollment validates courses through the saga; course content and reporting consume the relevant events.
- Spring Security validates RS256 JWT signatures via the identity service's public JWKS, issuer http://127.0.0.1:8081, and audience lms-api. Tokens use the original STUDENT, TEACHER and ADMIN role values in a roles array, email as the authenticated principal, a string subject user ID, and the team’s existing demo token lifetime. Only identity receives the private signing key when launching applications; its configured JwtEncoder is available for the identity developer to use after validating real credentials.
- The gateway and services accept Authorization: Bearer tokens or the original HttpOnly access_token cookie. Protected API requests require authentication, admin paths require ADMIN, and method security is enabled for service-specific roles and ownership checks. Unsafe browser/cookie requests require a trusted local frontend/gateway origin (Origin or Referer); do not remove this protection. A manual browser-auth POST must include a trusted Origin. Identity provides login, registration, token issuance and refresh/revocation; each service enforces its own domain authorization. The verification utility is not a login API and does not represent a real user.
- Development health endpoints, synthetic-authentication diagnostics, local HTTP, unauthenticated loopback configuration server, single-broker Kafka without TLS, and local RSA keys are development-only. Remove/restrict diagnostic routes, use appropriate production authentication, TLS, secret management, key rotation and broker security before any future deployment. No cloud or external model provider is used. Assessment sample-question drafting produces local development examples, not actual AI output.

Original Java source under backend/ and Project 2 documents under docs/ are migration references. Do not run the obsolete monolithic application or separately import the old shared-database SQL/Mongo scripts.

## Troubleshooting

- Check .local-development/logs/<application-name>.log for a local Java startup failure; check docker compose logs from infrastructure/docker for database or Kafka failures. The local launcher stops only its own child processes on failure.
- If config import fails, start configuration-server first. If JWT validation fails, ensure identity-service is running and local public/private keys are present.
- If the browser reports Axios "Unsupported protocol c:", `VITE_API_URL` is being read as a Windows filesystem path instead of an API URL. Set it to `/api` (or an absolute HTTP(S) URL) and restart Vite; the frontend warns and falls back to `/api` for invalid values.
- Never commit .env files, local signing keys, or logs. Docker Compose has already interpreted the database values; do not source its .env as a shell script.
- If a port is occupied, stop the previous process before starting another. Do not change shared port assignments without coordinating.
- Only for an intentional, disposable test reset: stop Spring Boot and the frontend, then from infrastructure/docker run docker compose down --volumes. This deletes all three local Docker data volumes, including databases and Kafka data. The next startup reseeds empty databases. Back up anything valuable first; this is never part of normal daily startup.

## Project demonstration

Use separate terminals so individual services can be stopped without affecting the rest.
From the project root, start Docker and package the applications:

    bash scripts/start-development-environment.sh
    bash ./mvnw clean install

Start the configuration server and Identity first, wait for each to become healthy, then start the rest, one command per terminal:

    bash scripts/Project_Demo/configuration-server.sh
    bash scripts/Project_Demo/identity-service.sh
    bash scripts/Project_Demo/course-service.sh
    bash scripts/Project_Demo/content-service.sh
    bash scripts/Project_Demo/enrollment-assessment-service.sh
    bash scripts/Project_Demo/review-service.sh
    bash scripts/Project_Demo/notification-reporting-service.sh
    bash scripts/Project_Demo/api-gateway.sh
    bash scripts/Project_Demo/frontend.sh

For frontend dependencies, run `npm ci` in frontend before its first launch.
Use Ctrl+C in just the terminal for the service you want to demonstrate failing. Run
that same launcher again to restore it. Do not run start-local-applications.sh alongside
these individual launchers (the ports would conflict). Stopping a service does not
remove Docker data; functions depending on that service may become unavailable.

Verify the integrated gateway APIs using `bash scripts/verify-final-live.sh` after all
services are healthy. For an initial untouched seed install only, use
`bash scripts/verify-initial-database-data.sh` as well. Once demo data is changed,
the exact initial counts naturally differ.
