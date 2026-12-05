#!/usr/bin/env bash
# Start Gym Tracker on http://localhost:8080 (set PORT to change it).
# Needs PostgreSQL: DB_URL, DB_USERNAME, DB_PASSWORD (environment or config/application.properties)
set -e
cd "$(dirname "$0")"
exec ./mvnw -q spring-boot:run
