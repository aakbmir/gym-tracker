#!/usr/bin/env bash
# Start Gym Tracker on http://localhost:8080 (set PORT to change it).
# Data is stored in an embedded database in ./data (or PostgreSQL if SPRING_DATASOURCE_URL is set)
set -e
cd "$(dirname "$0")"
exec ./mvnw -q spring-boot:run
