#!/bin/bash

set -euo pipefail

# Find the project's root directory.
repository_directory="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

# Move into the Docker configuration directory.
cd "$repository_directory/infrastructure/docker"

# Create the environment file if it does not exist.
if [ ! -f .env ]; then
    (
        umask 077
        cp .env.example .env
    )

    echo "Created infrastructure/docker/.env"
    echo "Enter your database passwords in the .env file."
    echo "Run this script again when you are finished."
    exit 0
fi

# Verify that Docker is running.
if ! docker info > /dev/null 2>&1; then
    echo "Docker is not running. Please start Docker Desktop."
    exit 1
fi

# Validate the Docker configuration.
docker compose config --quiet

# Build and start the containers.
echo "Starting the development environment..."
docker compose up --build -d --wait

# Display the container status.
docker compose ps

# Provision local authentication keys and Kafka topics without changing database data.
cd "$repository_directory"
java scripts/DevelopmentAuthentication.java generate "$repository_directory/.local-development/authentication"
bash infrastructure/kafka/create-development-topics.sh
echo "Development environment is ready."
