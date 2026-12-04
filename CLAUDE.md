# Gym Tracker — notes for Claude

- Spring Boot 3 / Java 21 / Thymeleaf. Storage is Excel files in `data/` via Apache POI (`storage/ExcelStore`). No database.
- Start: `./run.sh` (serves http://localhost:8080, PORT env var overrides). Tests: `./mvnw test`.
- Body-part pairings live in `model/TrainingSplit` (Chest+Triceps, Back+Biceps, others alone).
- Every service method does load → modify → save of a whole workbook; keep them `synchronized`.
- `data/*.xlsx` is the user's real data: never overwrite or reseed it; use a temp `GYMTRACKER_DATA_DIR` when testing.
- Sidebar lives in `templates/fragments/layout.html`; add new features there.
