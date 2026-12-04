#!/usr/bin/env bash
# Start Gym Tracker on http://localhost:8080 (set PORT to change it).
# Data is read from and written to ./data/*.xlsx
set -e
cd "$(dirname "$0")"
exec ./mvnw -q spring-boot:run
