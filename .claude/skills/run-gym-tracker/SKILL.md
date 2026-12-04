---
name: run-gym-tracker
description: Start the Gym Tracker web app (Spring Boot) and open it. Use when the user says "run", "start", "open" or "launch" the gym tracker / the app.
---

1. From the repository root run `./run.sh` in the background (it uses the Maven wrapper; first start downloads dependencies and can take a minute). Output goes to the terminal; redirect to `app.log` if running detached.
2. Wait until `curl -s -o /dev/null -w "%{http_code}" http://localhost:8080/` returns 200.
3. Tell the user to open http://localhost:8080 (if running in a cloud session, take screenshots with Playwright and show them instead).
4. To stop: `pkill -f spring-boot:run`.

The app reads and writes the Excel files in `data/` — that is the user's real data. For experiments, start with `GYMTRACKER_DATA_DIR=<temp dir> PORT=8081 ./run.sh`.
