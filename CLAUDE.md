# Gym Tracker — notes for Claude

- Spring Boot 3 / Java 21 / Thymeleaf. SQL database via `JdbcClient`: embedded H2 file in `data/` by default, PostgreSQL when `SPRING_DATASOURCE_URL` is set.
- Schema changes: add a new Flyway file `src/main/resources/db/migration/V<n>__<name>.sql`; never edit an applied one. SQL must run on both PostgreSQL and H2 (PostgreSQL mode).
- Start: `./run.sh` (http://localhost:8080, PORT overrides). Tests: `./mvnw test`; see README for running them on PostgreSQL.
- `seed/DataInitializer` fills empty tables (starter content or a one-time import of old `data/*.xlsx`); it must never touch tables that hold data.
- No automatic body-part pairing: Track Workout selects only the parts the user taps (`?parts=chest,triceps`). Weekly schedule in `model/WeeklySchedule`; lean-bulk targets in `model/WeightGoals`.
- `data/gymtracker.mv.db` is the user's real local data: never delete it; use a temp `SPRING_DATASOURCE_URL` when experimenting.
- Sidebar lives in `templates/fragments/layout.html`; add new features there.
- Deploy: Render (`render.yaml`, Docker) is the main target; Fly.io (`fly.toml`) also works. `config/DatabaseUrlEnvironmentPostProcessor` turns `DATABASE_URL` (postgres://) into Spring datasource settings. `config/SecurityConfig` enables a single-user login when `GYMTRACKER_PASSWORD` is set and refuses to start on Render (`RENDER`) or Fly (`FLY_APP_NAME`) without one. JS POSTs must send the CSRF token (`withCsrf` in app.js); forms using `th:action` get it automatically.
- Diet calories come from `service/NutritionService` + `nutrition/foods.csv` (per 100 g; units piece/slice/scoop/tbsp/tsp/cup in grams; optional cooked variant). Forms send `manual=true` to skip the calculation. Editing a plan item without changing food/quantity keeps its stored numbers.
- Diet Today ticks single foods: `DietService.foods(item)` splits a plan item's quantity into `PlanFood`s (shares scaled to the item's stored totals). `diet_log.component` = food index (null = whole item, legacy), `diet_log.quantity` = amount eaten.
- No separate leg-day checklist: its warm-ups/stretches are exercises (Legs A → Legs, Legs B → Glutes; equipment "Warm-up"/"Stretch"), see `seed/LegRoutines` and the Java migration `db/migration/V4__leg_checklist_to_exercises` (drops `mobility_*`). Calendar/`/day/{today}` go to `/today`; Today's Workout is not in the sidebar.
- `seed/DataCopy` (runs first, only with `GYMTRACKER_COPY_FROM`) copies all tables from another DB (local H2 file) into the configured one, keeping ids and resetting identity counters. Keep its `TABLES` list in step with new tables. A shared database uses its own schema (`currentSchema=gym`, `SPRING_FLYWAY_SCHEMAS=gym`).
