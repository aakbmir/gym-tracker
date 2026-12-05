# Gym Tracker — notes for Claude

- Spring Boot 3 / Java 21 / Thymeleaf. SQL database via `JdbcClient`: embedded H2 file in `data/` by default, PostgreSQL when `SPRING_DATASOURCE_URL` is set.
- Schema changes: add a new Flyway file `src/main/resources/db/migration/V<n>__<name>.sql`; never edit an applied one. SQL must run on both PostgreSQL and H2 (PostgreSQL mode).
- Start: `./run.sh` (http://localhost:8080, PORT overrides). Tests: `./mvnw test`; see README for running them on PostgreSQL.
- `seed/DataInitializer` fills empty tables (starter content or a one-time import of old `data/*.xlsx`); it must never touch tables that hold data.
- Body-part pairings live in `model/TrainingSplit`; weekly schedule in `model/WeeklySchedule`; lean-bulk targets in `model/WeightGoals`.
- `data/gymtracker.mv.db` is the user's real local data: never delete it; use a temp `SPRING_DATASOURCE_URL` when experimenting.
- Sidebar lives in `templates/fragments/layout.html`; add new features there.
