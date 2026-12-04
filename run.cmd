@echo off
rem Start Gym Tracker on http://localhost:8080. Data lives in .\data\*.xlsx
cd /d "%~dp0"
call mvnw.cmd -q spring-boot:run
