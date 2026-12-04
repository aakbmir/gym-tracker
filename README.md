# Gym Tracker

A personal workout and diet tracker. Spring Boot + Thymeleaf web app that uses **Excel files in the
`data/` folder as its database** — no database server to install. Open any `.xlsx` in Excel to see
or back up your data.

## Run it

Requires Java 21+ (Maven is downloaded automatically by the wrapper).

```bash
./run.sh          # macOS / Linux
run.cmd           # Windows
```

Then open **http://localhost:8080**. Use `PORT=9090 ./run.sh` for another port.

From Claude Code, just say **"run the gym tracker"** (or `/run`) — the project skill in
`.claude/skills/run-gym-tracker` tells Claude how to start it.

To build a standalone jar for hosting later: `./mvnw package` → `target/gym-tracker-0.1.0.jar`
(run with `java -jar`, set `GYMTRACKER_DATA_DIR` to point at the data folder).

## Features

| Sidebar item | What it does |
|---|---|
| **Dashboard** | Today's session from the weekly schedule (Mon Chest+Triceps, Tue Legs A, Wed Back+Biceps, Thu Shoulders, Fri Legs B), days trained this week, today's calories/protein, today's logged exercises, last time each split was trained. |
| **Add Workouts** | One page per body part (Chest, Triceps, Back, Biceps, Shoulders, Legs, Glutes, Abs). Add, edit and delete exercises with equipment, target sets × reps and notes. |
| **Track Workout** | Pick a body part — its partner is auto-selected (Chest ↔ Triceps, Back ↔ Biceps; Shoulders, Legs, Glutes, Abs are on their own). Every exercise shows when you last did it and your top set. Open an exercise to see **last session set by set (reps + weight)**, your bests, full history, and log today's sets (pre-filled with last time's numbers). Any past date can be logged or edited. |
| **Body Weight** | One weigh-in per week (same day, morning); a second reading in the same Mon–Sun week replaces the first, and the dashboard shows when it is due. The gain rate is a trend line through the last 4 weeks of readings. Shows a chart with the +0.15–0.35 kg/week target band, projections for 74–75 kg (1 Mar 2027) and 77 kg, and the advice from your rules: under 0.15 → add 10–15 g olive oil; 0.15–0.35 → no change; over 0.5 after week 2 → remove ~150 kcal; no gain in 4 weeks at ~2,900 kcal → see the GP. |
| **Leg Day Checklist** | Warm-up (before) and flexibility (after) tick lists for Legs A (Tue) and Legs B (Fri), saved per day. Opens on the right routine for the day. |
| **Calendar** | Month view: which body parts you trained each day and calories eaten. Click a day for the full breakdown. |
| **Diet Today** | The meal plan grouped by meal with a tick box per item. Totals (calories, protein, % of plan) update as you tick. Add off-plan foods. Browse any date. |
| **Diet Plan** | Add, edit and delete plan items (meal, food, quantity, kcal, protein). |

## Data files (`data/`)

| File | Sheets |
|---|---|
| `chest.xlsx`, `triceps.xlsx`, `back.xlsx`, `biceps.xlsx`, `shoulders.xlsx`, `legs.xlsx`, `glutes.xlsx`, `abs.xlsx` | **Exercises** (ID, Exercise, Equipment, Target Sets, Target Reps, Notes) · **Workout Log** (Date, Exercise ID, Exercise, Set, Reps, Weight (kg), Notes) — one row per set |
| `bodyweight.xlsx` | **Weigh-ins** (Date, Weight (kg), Notes), one row per week, created on first start |
| `mobility.xlsx` | **Routines** (ID, Routine, Phase, Item, Dose, Notes) · **Daily Log** (Date, Item ID, Routine, Item), created on first start |
| `diet.xlsx` | **Diet Plan** (ID, Meal, Food, Quantity, Calories, Protein, Carbs, Fat) · **Daily Log** (Date, Item ID, Meal, Food, Calories, Protein, Carbs, Fat) — one row per item eaten; off-plan items have a negative ID |

Missing files are recreated with starter content on startup. You can edit the files in Excel while
the app is stopped (dates as `yyyy-mm-dd` or real Excel dates both work). Commit the `data/` folder
to keep your history in git.

> Loaded from the lean-bulk context (4 Dec 2026): the 6-meal diet (≈2,660 kcal · 179 g protein ·
> 334 g carbs · 73 g fat), the exercise library per body part (role and equipment alternatives in
> the Notes column; Legs A/B exercises are tagged by day) and the Mon–Fri schedule shown on the
> dashboard (`model/WeeklySchedule`).

## Code layout

```
src/main/java/com/gymtracker/
  model/        BodyPart, TrainingSplit (pairings), Exercise, SetEntry, WorkoutSession, Diet*
  storage/      ExcelStore — reads/writes .xlsx with Apache POI (atomic writes)
  repository/   WorkoutRepository (one workbook per body part), DietRepository, SeedData
  service/      WorkoutService, DietService
  web/          Controllers + Fmt (template helpers)
src/main/resources/templates/   Thymeleaf pages (fragments/layout.html holds the sidebar)
src/main/resources/static/      app.css, app.js
```

Tests: `./mvnw test`.
