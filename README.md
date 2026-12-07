# Gym Tracker

A personal workout and diet tracker: a Spring Boot + Thymeleaf web app backed by **PostgreSQL**.

## Run it locally (IntelliJ, profile `local`)

Requires Java 21+.

1. Create `src/main/resources/application-local.properties` (git-ignored, never commit it) with your database:

   ```properties
   spring.datasource.url=jdbc:postgresql://<host>/<database>?sslmode=require
   spring.datasource.username=<user>
   spring.datasource.password=<password>
   ```

2. In IntelliJ: Run → Edit Configurations → *GymTrackerApplication* → **Active profiles**: `local`.
3. Run it and open **http://localhost:8080**. There is no login page locally (no `GYMTRACKER_PASSWORD`).

This connects to the real database, so whatever you tick, add or delete locally changes your real data.
From the command line (Windows): `mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local`.

From Claude Code, just say **"run the gym tracker"** (or `/run`) — the project skill in
`.claude/skills/run-gym-tracker` tells Claude how to start it.

To build a standalone jar for hosting: `./mvnw package` → `target/gym-tracker-0.1.0.jar`
(run with `java -jar`).

## Database

PostgreSQL only. These are required (the app does not start without them; a missing `DB_URL` shows as
"URL must start with 'jdbc'"):

| Setting | Value |
|---|---|
| `DB_URL` | `jdbc:postgresql://host:5432/dbname?sslmode=require` |
| `DB_USERNAME`, `DB_PASSWORD` | the database user |
| `DB_SCHEMA` | optional, default `gym` |

Set these as environment variables (Render); locally the `local` profile sets them (see *Run it locally*).

All tables live in their own schema, `gym` (change it with `DB_SCHEMA`), so the database can be shared with another app.
Hibernate creates missing tables and columns from the entity classes at start-up (`ddl-auto=update`; it never drops anything).
The app adds no starter data: everything (exercises, diet plan, foods) lives in the tables.

| Table | Holds |
|---|---|
| `exercises_master` | Exercise library (body part, name, equipment, target sets × reps, notes) |
| `exercise_sets` | Every logged set (date, exercise, set, reps, weight, notes) |
| `workout_plan` | Exercises picked for a day's workout, with a done tick |
| `diet_items` / `diet_log` | Diet plan and what was eaten per day (off-plan food has no plan item) |
| `weigh_in` | One body-weight reading per week |
| `food_master` | The foods the calorie calculator knows (per 100 g) |
| `excluded_foods` | Foods you ate that weren't found in `food_master`, to add later |

## Deploy to Render

The repo has a `Dockerfile` and a `render.yaml` Blueprint. When hosted, the app **requires a login**: it refuses to start without `GYMTRACKER_PASSWORD`.

**1. Get a database that doesn't expire.** Render's free Postgres is deleted 30 days after creation, so use a paid Render Postgres or a free [Neon](https://neon.tech) project. Note its host, database name, user and password.

**2. Create the service:** Render Dashboard → **New → Blueprint** → connect GitHub and pick `gym-tracker`. Render reads `render.yaml` and asks for:
- `DB_URL`: `jdbc:postgresql://<host>/<database>?sslmode=require`
- `DB_USERNAME`, `DB_PASSWORD`: the database user and password
- `GYMTRACKER_USERNAME`: your login name
- `GYMTRACKER_PASSWORD`: a long password

**3.** Click **Apply**. The first build takes a few minutes. Your site is at `https://gym-tracker-xxxx.onrender.com`.

Every push to `main` redeploys. The free instance sleeps after 15 minutes idle, so the first visit after a break takes about a minute.
To change the database later: service → **Environment** → edit the `DB_*` values → **Save, rebuild, and deploy**.

Without `GYMTRACKER_PASSWORD` (as when running locally) the app has no login page.

## Features

- **Diet History** (Diet & Weight → Diet History): total kcal and macros you ate each day vs the plan — bar chart with the plan line, averages, days on plan (±10%), week-by-week and day-by-day tables (calories with % of plan, protein, carbs, fat; tap a date to open it); 7 / 30 / 90 days / all.
- **Diet Today, food by food**: each meal lists its foods separately ("3 eggs (150 g)", "Oats 50 g", "Whey 1 scoop") — tick the ones you ate, use ✎ to change the amount just for that day (e.g. 2 eggs; recalculated, plan untouched), and "+ Add food to this meal" for anything else.
- **Automatic calories**: on Diet Plan and Diet Today you type the food and quantity ("Chicken breast 200 g", "3 eggs", "whey 1 scoop, oats 50 g") and kcal, protein, carbs and fat are worked out from the `food_master` table (about 4,300 foods, per 100 g, raw/dry unless you write "cooked"): ingredients, fruit and vegetables (Indian ones too), Indian, British, American, Turkish, Bosnian and Middle Eastern dishes, kebabs, shawarma, fast-food chains (McDonald's, KFC, Burger King, Al Baik, …), pizza and drinks by size, coffee, ice cream and sweets. A dish name alone counts as one usual serving; "1 plate", "1 can", "1 glass" work too. The food box suggests foods from the list as you type.
- **Food List** (Diet & Weight → Food List): search `food_master` and add your own foods (per 100 g or per serving). A food you eat that isn't in the list is noted in `excluded_foods` and shown under *Not found yet*, so you can look up its calories later and add it with one click.
- **Today's Workout** (open it from the dashboard, or with *Open workout* on any calendar day): it lists every exercise you picked for that day **and every exercise you logged sets for** (shown as done), so a workout you logged straight from Track Workout is there too. To add more, in Track Workout tick the exercises you'll do and press *Start workout*, then work through only those — tick each one done (logging sets ticks it automatically) and watch the progress bar.

| Sidebar item | What it does |
|---|---|
| **Dashboard** | Today's training at the top: each body part you logged today with its total sets, then each exercise with its sets and top weight. Below, **This week** (last 7 days) and **This month** (last 30 days): days trained, sets, days per body part, average daily kcal and protein vs plan, body weight (latest and change). |
| **Add Workouts** | One page per body part (Chest, Triceps, Back, Biceps, Shoulders, Legs, Glutes, Abs). Add, edit and delete exercises with equipment, target sets × reps and notes. |
| **Track Workout** (not in the sidebar: Dashboard → *Start workout*, or *Track* on an Add Workouts page) | Tap the body parts you're training — one, two or any mix; nothing is selected for you. Every exercise shows when you last did it and your top set. Open an exercise to see **last session set by set (reps + weight)**, your bests, full history, and log today's sets (pre-filled with last time's numbers). Any past date can be logged or edited. |
| **Body Weight** | One weigh-in per week (same day, morning); a second reading in the same Mon–Sun week replaces the first, and the dashboard shows when it is due. The gain rate is a trend line through the last 4 weeks of readings. Shows a chart with the +0.15–0.35 kg/week target band, projections for 74–75 kg (1 Mar 2027) and 77 kg, and the advice from your rules: under 0.15 → add 10–15 g olive oil; 0.15–0.35 → no change; over 0.5 after week 2 → remove ~150 kcal; no gain in 4 weeks at ~2,900 kcal → see the GP. |
| **Leg-day warm-ups & stretches** | Ordinary exercises: Legs A (Tue) under **Legs**, Legs B (Fri) under **Glutes**. Equipment "Warm-up" items sit at the top of the list, "Stretch" items at the bottom. |
| **View Workouts** (Workout group; the calendar) | Month view: which body parts you trained each day and calories eaten. Tap any day, today included, for that day's workout (sets per exercise) and diet (what was eaten, kcal and macros). |
| **Diet Today** | The meal plan grouped by meal with a tick box per item. Totals (calories, protein, % of plan) update as you tick. Add off-plan foods. Browse any date. |
| **Diet Plan** | Add, edit and delete plan items (meal, food, quantity, kcal, protein). |

## Code layout

The code uses Lombok. In IntelliJ the Lombok plugin is bundled; if it asks, allow *annotation processing*
(Settings → Build → Compiler → Annotation Processors → Enable).


```
src/main/java/com/gymtracker/
  controller/   Spring MVC controllers, one per page area
  shared/       Used across the app: GlobalModel (sidebar data, error pages), Fmt (template helpers), NotFoundException
  model/        Records and enums the pages use: BodyPart, Exercise, SetEntry, WorkoutSession, Diet*, forms, ...
  service/      WorkoutService, WorkoutPlanService, DietService, WeightService, NutritionService
  config/       SecurityConfig (login)
  entity/       JPA entities (Lombok @Getter/@Setter/@Builder), one per table
  repository/   Spring Data JPA repositories
src/main/resources/templates/   Thymeleaf pages (fragments/layout.html holds the sidebar)
src/main/resources/static/      app.css, app.js, diet-chart.js, weight-chart.js
```

Formatting: the code is formatted by [Spotless](https://github.com/diffplug/spotless) (Palantir Java Format).
Run `./mvnw spotless:apply` before committing; `./mvnw verify` fails if a file is not formatted.

Tests: `./mvnw test` runs the unit tests (nutrition calculation, weight trend); they need no database.
