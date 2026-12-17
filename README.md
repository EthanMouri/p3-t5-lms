# p2-team5-lms

## Team Members
- Sam Kauffman
- Taylor Brannon
- Nicholas Castelluzzo
- Ethan Mouri
- Krishna Shivkumar
- Ryan Chan

## Setup Instructions

### Prerequisites

- JDK 25
- Maven (the project includes Maven Wrapper, so a separate Maven installation is not required)
- Node.js and npm
- MySQL Server and MySQL Workbench
- MongoDB and `mongosh`
- Git

### 1. Clone the Repository

```bash
git clone https://github.com/ttbr225/p2-t5-lms.git
cd p2-t5-lms
```

### 2. Set Up MySQL

1. Start MySQL Server.
2. Open MySQL Workbench.
3. Open `SQL/initial_sql_setup.sql`.
4. Run the script in MySQL Workbench.
5. Keep the database name, username, and password created or selected by the script for the backend environment configuration.

Do not run the setup script through the backend; execute it directly in MySQL Workbench.

### 3. Set Up MongoDB

Install **MongoDB Community Server** and **MongoDB Shell (`mongosh`)**. Compass is optional and does not replace the server.

Run the following commands from the repository root—the folder containing `backend`, `frontend`, `SQL`, and `NoSQL`.

#### Start the server

**macOS Terminal:**

```bash
mkdir -p NoSQL/.runtime/data
mongod --dbpath "$PWD/NoSQL/.runtime/data" --bind_ip 127.0.0.1 --port 27017
```

**Windows PowerShell:**

```powershell
New-Item -ItemType Directory -Force -Path ".\NoSQL\.runtime\data"
mongod --dbpath "$PWD\NoSQL\.runtime\data" --bind_ip 127.0.0.1 --port 27017
```

Leave this terminal running. If MongoDB is already running on port `27017`, reuse that server instead of starting another.

#### Load the starting data

Keep Spring stopped and complete the MySQL setup first.

Open a second terminal at the repository root and run:

```bash
mongosh "mongodb://127.0.0.1:27017/lms_content" --file NoSQL/initial_mongo_setup.js
```

The script creates `lms_content`, its collections, and the starting data. It **replaces existing data in `lms_content`**; other databases are unchanged.

Successful output ends with:

```text
LMS Mongo setup complete. Other databases were not changed.
```

Use this setting in `backend/.env`:

```properties
LMS_MONGO_URI=mongodb://127.0.0.1:27017/lms_content
```

Keep MongoDB running while using the application. For future sessions, restart the server with the same storage folder; only rerun the setup file when intentionally resetting the LMS data.

Replace the path with the absolute path to the script on your machine.

### 4. Configure the Backend

The backend reads environment variables through `backend/.env`. Spring also loads the variables through `backend/src/main/resources/application.properties`.

Create `backend/.env` if it does not already exist, then add:

```properties
DB_URL=jdbc:mysql://localhost:3306/<database_name>
DB_USERNAME=<mysql_username>
DB_PASSWORD=<mysql_password>
JWT_SECRET=<a-long-random-secret-key>
LMS_MONGO_URI=mongodb://localhost:27017
```

- Replace `<database_name>` with the database name created by `initial_sql_setup.sql`.
- Replace the MySQL values with the credentials for your local MySQL Server.
- Use a unique, long random value for `JWT_SECRET`; do not commit the real value.
- Change `LMS_MONGO_URI` if MongoDB is not running locally on port `27017`.

The application properties file is at:

```text
backend/src/main/resources/application.properties
```

It should keep the existing Spring placeholders:

```properties
spring.config.import=optional:file:.env[.properties]
spring.datasource.url=${DB_URL}
spring.datasource.username=${DB_USERNAME}
spring.datasource.password=${DB_PASSWORD}
spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver
jwt.secret=${JWT_SECRET}
lms.mongo.uri=${LMS_MONGO_URI:}
```

Normally, there is no need to replace these placeholders with credentials directly. Keeping credentials in `backend/.env` prevents secrets from being stored in `application.properties`. Restart the backend whenever environment values change.

### 5. Configure the Frontend

Create `frontend/.env` if it does not already exist:

```properties
BASE_URL=http://localhost:8080/api

VITE_USE_MOCK=false
VITE_API_URL=/api
```

- `VITE_API_URL` is the Spring Boot API base URL.
- Set `VITE_USE_MOCK=false` to use the real backend. Omitting this setting or setting it to another value may enable frontend mock behavior.
- Keep `VITE_API_URL` pointing to `/api` paths when running both applications locally.

Restart the Vite development server after changing `frontend/.env`.

### 6. Start the Applications

Start the backend:

```bash
cd backend
./mvnw.cmd spring-boot:run
```

On non-Windows systems, use:

```bash
cd backend
./mvnw spring-boot:run
```

In a second terminal, start the frontend:

```bash
cd frontend
npm install
npm run dev
```

Open the frontend URL printed by Vite, normally `http://localhost:5173`. The backend uses port `8080` by default.

### Optional Commands

Backend tests:

```bash
cd backend
./mvnw.cmd test
```

Frontend tests:

```bash
cd frontend
npm test
```

Frontend production build:

```bash
cd frontend
npm run build
```

## Project Description

This project is a full-stack Learning Management System for managing courses and educational content. It uses a React and TypeScript frontend with a Java and Spring Boot backend.

The application combines MySQL for structured LMS data and MongoDB for document-based lesson and assessment content. The backend provides authenticated REST APIs for:

- Course and class management
- Modules and lesson content
- Student lesson progress
- Assessment authoring and attempts
- Notifications
- Course reviews and reactions
- Administrative users and dashboards

The frontend supports role-based experiences for students, instructors, and administrators. It includes React Router, Tailwind CSS, JWT-based authentication, Axios API integration, and Vite development tooling.
