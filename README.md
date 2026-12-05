# Gym Tracker

A personal workout and diet tracker. Spring Boot + Thymeleaf web app backed by a SQL database:
**PostgreSQL** when hosted, or an **embedded H2 database** in `data/` when you run it on your own
computer (nothing to install). The sidebar's **Download backup (.xlsx)** exports everything to one
Excel workbook.

## Run it

Requires Java 21+ (Maven is downloaded automatically by the wrapper).

```bash
./run.sh          # macOS / Linux
run.cmd           # Windows
```

Then open **http://localhost:8080**. Use `PORT=9090 ./run.sh` for another port.

From Claude Code, just say **"run the gym tracker"** (or `/run`) — the project skill in
`.claude/skills/run-gym-tracker` tells Claude how to start it.

To build a standalone jar for hosting: `./mvnw package` → `target/gym-tracker-0.1.0.jar`
(run with `java -jar`).

## Database

| Where | Configuration |
|---|---|
| Your computer (default) | Embedded H2 database file `data/gymtracker.mv.db`. Nothing to set up. Not committed to git. |
| PostgreSQL | Set `DB_URL=jdbc:postgresql://host:5432/dbname?sslmode=require`, `DB_USERNAME`, `DB_PASSWORD`, and optionally `DB_SCHEMA` (e.g. `gym`, to keep the tables in their own schema when the database is shared with another app). |

Set these as environment variables (Render, Fly) or, on your computer, in `config/application.properties`
(copy `config/application.properties.example`; the file is git-ignored, so the password stays off GitHub).

The schema is created and upgraded automatically by Flyway (`src/main/resources/db/migration`).
On a new, empty database migration `V5__starter_data.sql` adds the lean-bulk exercise library (with the
leg-day warm-ups and stretches) and diet plan. It only fills empty tables, so existing data is never touched.

| Table | Holds |
|---|---|
| `exercise` | Exercise library (body part, name, equipment, target sets × reps, notes) |
| `set_entry` | Every logged set (date, exercise, set, reps, weight, notes) |
| `diet_item` / `diet_log` | Diet plan and what was eaten per day (off-plan food has no plan item) |
| `weigh_in` | One body-weight reading per week |

## Deploy to Render

The repo has a `Dockerfile` and a `render.yaml` Blueprint. When hosted, the app **requires a login**: it refuses to start without `GYMTRACKER_PASSWORD`.

**1. Get a database that doesn't expire.** Render's free Postgres is deleted 30 days after creation, so use a paid Render Postgres or a free [Neon](https://neon.tech) project. Note its host, database name, user and password.

**2. Create the service:** Render Dashboard → **New → Blueprint** → connect GitHub and pick `gym-tracker`. Render reads `render.yaml` and asks for:
- `DB_URL`: `jdbc:postgresql://<host>/<database>?sslmode=require`
- `DB_USERNAME`, `DB_PASSWORD`: the database user and password
- `DB_SCHEMA`: `gym` (any name; keeps the tables apart if the database is shared)
- `GYMTRACKER_USERNAME`: your login name
- `GYMTRACKER_PASSWORD`: a long password

**3.** Click **Apply**. The first build takes a few minutes. Your site is at `https://gym-tracker-xxxx.onrender.com`.

Every push to `main` redeploys. The free instance sleeps after 15 minutes idle, so the first visit after a break takes about a minute.
On a fresh database the app starts with the starter exercise library and diet plan (migration V5). To bring the data you entered locally, see below.
To change the database later: service → **Environment** → edit the `DB_*` values → **Save, rebuild, and deploy**.

## Move your local data to another database

Everything you saved on localhost is in `data/gymtracker.mv.db`. To copy it into a PostgreSQL database, start the
app **once on your computer** pointed at that database with the copy switch on:

1. Copy `config/application.properties.example` to `config/application.properties` and fill in `DB_URL`,
   `DB_USERNAME`, `DB_PASSWORD`, `DB_SCHEMA`.
2. Uncomment the `GYMTRACKER_COPY_FROM=...` line and start the app (IntelliJ or `./run.sh`). It brings the local
   file up to date, copies every table with its ids and logs `Data copy finished`.
3. Check your data at http://localhost:8080, stop the app and comment the `GYMTRACKER_COPY_FROM` line out again.

The copy refuses to run if the target already holds gym-tracker data (`GYMTRACKER_COPY_REPLACE=true` deletes that
data first). Never set `GYMTRACKER_COPY_FROM` on Render. The local file stays as it was, as a backup.

## Deploy to Fly.io (alternative)

The repo has a `Dockerfile` and `fly.toml`. On Fly the app uses Fly Managed Postgres and login rules are the same as on Render.

1. Install flyctl (`brew install flyctl`, or `curl -L https://fly.io/install.sh | sh`; on Windows `pwsh -Command "iwr https://fly.io/install.ps1 -useb | iex"`) and run `fly auth login`.
2. In the repo folder: `fly launch --no-deploy`. Keep the existing `fly.toml`. Pick a unique app name and the region nearest you. Say **no** to any database it offers.
3. Create the database (`fly mpg create`, same region, smallest plan), read its host, database, user and password
   (`fly mpg status <cluster-id>` or the Fly dashboard), and set them:
   ```
   fly secrets set DB_URL='jdbc:postgresql://<host>:5432/<database>?sslmode=require' DB_USERNAME=<user> DB_PASSWORD=<password>
   ```
4. Set your login: `fly secrets set GYMTRACKER_USERNAME=<name> GYMTRACKER_PASSWORD=<long password>`
5. `fly deploy`, then `fly open`.

Logs: `fly logs`. The machine stops when idle and starts on the next visit; the first load after a pause takes a few seconds.
On a fresh database the app starts with the starter exercise library and diet plan; to bring your local data, see *Move your local data* above.

Login settings work locally too: `GYMTRACKER_PASSWORD=... ./run.sh`. Without a password the app stays open, which is fine on your own computer.

## Features

- **Diet History** (Diet & Weight → Diet History): total kcal and macros you ate each day vs the plan — bar chart with the plan line, averages, days on plan (±10%), week-by-week and day-by-day tables (calories with % of plan, protein, carbs, fat; tap a date to open it); 7 / 30 / 90 days / all.
- **Diet Today, food by food**: each meal lists its foods separately ("3 eggs (150 g)", "Oats 50 g", "Whey 1 scoop") — tick the ones you ate, use ✎ to change the amount just for that day (e.g. 2 eggs; recalculated, plan untouched), and "+ Add food to this meal" for anything else.
- **Automatic calories**: on Diet Plan and Diet Today you type the food and quantity ("Chicken breast 200 g", "3 eggs", "whey 1 scoop, oats 50 g") and kcal, protein, carbs and fat are worked out from the built-in table `src/main/resources/nutrition/foods.csv` (per 100 g, raw/dry unless you write "cooked"). Add a line there to teach it a new food; for packaged food it doesn't know, tick *Enter calories myself*.
- **Today's Workout** (open it from the Calendar by tapping today, or from the dashboard): in Track Workout tick the exercises you'll do and press *Start workout*, then work through only those — tick each one done (logging sets ticks it automatically) and watch the progress bar.

| Sidebar item | What it does |
|---|---|
| **Dashboard** | Today's training at the top: each body part you logged today with its total sets, then each exercise with its sets and top weight. Below, **This week** (last 7 days) and **This month** (last 30 days): days trained, sets, days per body part, average daily kcal and protein vs plan, body weight (latest and change). |
| **Add Workouts** | One page per body part (Chest, Triceps, Back, Biceps, Shoulders, Legs, Glutes, Abs). Add, edit and delete exercises with equipment, target sets × reps and notes. |
| **Track Workout** | Tap the body parts you're training — one, two or any mix; nothing is selected for you. Every exercise shows when you last did it and your top set. Open an exercise to see **last session set by set (reps + weight)**, your bests, full history, and log today's sets (pre-filled with last time's numbers). Any past date can be logged or edited. |
| **Body Weight** | One weigh-in per week (same day, morning); a second reading in the same Mon–Sun week replaces the first, and the dashboard shows when it is due. The gain rate is a trend line through the last 4 weeks of readings. Shows a chart with the +0.15–0.35 kg/week target band, projections for 74–75 kg (1 Mar 2027) and 77 kg, and the advice from your rules: under 0.15 → add 10–15 g olive oil; 0.15–0.35 → no change; over 0.5 after week 2 → remove ~150 kcal; no gain in 4 weeks at ~2,900 kcal → see the GP. |
| **Leg-day warm-ups & stretches** | Ordinary exercises: Legs A (Tue) under **Legs**, Legs B (Fri) under **Glutes**. Equipment "Warm-up" items sit at the top of the list, "Stretch" items at the bottom. (They used to be a separate Leg Day Checklist page; migration V4 moved them.) |
| **Calendar** | Month view: which body parts you trained each day and calories eaten. Tap today to open Today's Workout; tap any other day for that day's full breakdown. |
| **Diet Today** | The meal plan grouped by meal with a tick box per item. Totals (calories, protein, % of plan) update as you tick. Add off-plan foods. Browse any date. |
| **Diet Plan** | Add, edit and delete plan items (meal, food, quantity, kcal, protein). |

## Code layout

The code uses Lombok. In IntelliJ the Lombok plugin is bundled; if it asks, allow *annotation processing*
(Settings → Build → Compiler → Annotation Processors → Enable).


```
src/main/java/com/gymtracker/
  entity/       JPA entities (Lombok @Getter/@Setter/@Builder), one per table
  repository/   Spring Data JPA repositories
  model/        Records the pages use: BodyPart, Exercise, SetEntry, WorkoutSession, Diet*, ...
  service/      WorkoutService, WorkoutPlanService, DietService, WeightService, NutritionService
  config/       SecurityConfig (login), DatabaseSchemaConfig (DB_SCHEMA)
  seed/         DataCopy — one-time copy of local data into another database (temporary)
  storage/      ExcelStore — writes the Download backup .xlsx
src/main/java/db/migration/      V4 (Java migration: leg-day checklist → exercises)
src/main/resources/db/migration/ V1–V3 schema, V5 starter data
  web/          Controllers + Fmt (template helpers)
src/main/resources/templates/   Thymeleaf pages (fragments/layout.html holds the sidebar)
src/main/resources/static/      app.css, app.js
```

Formatting: the code is formatted by [Spotless](https://github.com/diffplug/spotless) (Palantir Java Format).
Run `./mvnw spotless:apply` before committing; `./mvnw verify` fails if a file is not formatted.

Tests: `./mvnw test` (H2). Against PostgreSQL:
`./mvnw test -Dtest.pg.app=jdbc:postgresql://localhost:5432/gym_app -Dtest.pg.legacy=jdbc:postgresql://localhost:5432/gym_legacy`
(two empty databases).
