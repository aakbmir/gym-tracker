---
name: run-gym-tracker
description: Start the Gym Tracker web app (Spring Boot) and open it. Use when the user says "run", "start", "open" or "launch" the gym tracker / the app.
---

1. From the repository root run `./mvnw -q spring-boot:run` in the background with the database settings as environment variables (first start downloads dependencies and can take a minute); redirect the output to a log file. With the user's own `application-local.properties`, add `-Dspring-boot.run.profiles=local` instead.
2. Wait until `curl -s -o /dev/null -w "%{http_code}" http://localhost:8080/` returns 200.
3. Tell the user to open http://localhost:8080 (if running in a cloud session, take screenshots with Playwright and show them instead).
4. To stop: `pkill -f spring-boot:run`.

The app needs PostgreSQL: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` as environment variables, or the git-ignored `src/main/resources/application-local.properties` (profile `local`); that database holds the user's real data. For experiments, point `DB_URL` at a throwaway PostgreSQL (e.g. `docker run -d -e POSTGRES_PASSWORD=pw -p 5432:5432 postgres:16`) and use `PORT=8081`. A new database starts empty (no starter data): add a few exercises, diet plan items and `food_master` rows to try things out.
