@echo off
rem Start Gym Tracker on http://localhost:8080. Needs PostgreSQL: DB_URL, DB_USERNAME, DB_PASSWORD (environment or config\application.properties)
cd /d "%~dp0"
call mvnw.cmd -q spring-boot:run
