@echo off
rem Start Gym Tracker on http://localhost:8080. Data is stored in an embedded database in .\data
cd /d "%~dp0"
call mvnw.cmd -q spring-boot:run
