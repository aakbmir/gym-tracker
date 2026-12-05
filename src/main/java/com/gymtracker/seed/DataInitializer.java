package com.gymtracker.seed;

import com.gymtracker.model.BodyPart;
import com.gymtracker.model.DietItem;
import com.gymtracker.model.Exercise;
import com.gymtracker.model.MobilityItem;
import com.gymtracker.service.DietService;
import com.gymtracker.service.WeightService;
import com.gymtracker.service.WorkoutService;
import com.gymtracker.storage.Cells;
import com.gymtracker.storage.ExcelStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.*;

/**
 * Fills empty tables on startup. If the Excel files of the earlier file-based version are in
 * the data folder, their contents (library, logs, ticks, weigh-ins) are imported; otherwise the
 * lean-bulk starter content is used. Tables that already hold data are never touched.
 */
@Component
public class DataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final JdbcClient db;
    private final ExcelStore excel;
    private final WorkoutService workouts;
    private final DietService diet;
    private final WeightService weights;
    private final Path dataDir;

    public DataInitializer(JdbcClient db, ExcelStore excel, WorkoutService workouts, DietService diet,
                           WeightService weights,
                           @Value("${gymtracker.data-dir:data}") String dataDir) {
        this.db = db;
        this.excel = excel;
        this.workouts = workouts;
        this.diet = diet;
        this.weights = weights;
        this.dataDir = Path.of(dataDir);
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (isEmpty("exercise")) exercises();
        if (isEmpty("diet_item")) diet();
        if (isEmpty("weigh_in")) weighIns();
    }

    private boolean isEmpty(String table) {
        return db.sql("select count(*) from " + table).query(Integer.class).single() == 0;
    }

    private Optional<Map<String, List<List<String>>>> legacy(String fileName) {
        Path file = dataDir.resolve(fileName);
        if (!Files.exists(file)) return Optional.empty();
        try {
            return Optional.of(excel.read(file));
        } catch (RuntimeException e) {
            log.warn("Could not read {}: {}", file, e.getMessage());
            return Optional.empty();
        }
    }

    private void exercises() {
        int imported = 0;
        for (BodyPart part : BodyPart.values()) {
            var sheets = legacy(part.getSlug() + ".xlsx");
            if (sheets.isEmpty()) {
                int pos = 1;
                for (Exercise ex : SeedData.exercises(part)) workouts.insertExercise(part, ex, pos++);
                continue;
            }
            Map<Integer, Integer> ids = new HashMap<>();
            int pos = 1;
            for (List<String> r : sheets.get().getOrDefault("Exercises", List.of())) {
                if (Cells.str(r, 1).isEmpty()) continue;
                Exercise ex = new Exercise(0, Cells.str(r, 1), Cells.str(r, 2), Math.max(1, Cells.integer(r, 3)),
                        Cells.str(r, 4), Cells.str(r, 5));
                ids.put(Cells.integer(r, 0), workouts.insertExercise(part, ex, pos++));
            }
            for (List<String> r : sheets.get().getOrDefault("Workout Log", List.of())) {
                LocalDate date = Cells.date(r, 0);
                Integer id = ids.get(Cells.integer(r, 1));
                if (date == null || id == null) continue;
                workouts.insertSet(id, date, Cells.integer(r, 3), Cells.integer(r, 4), Cells.decimal(r, 5), Cells.str(r, 6));
                imported++;
            }
            log.info("Imported {} from {}.xlsx", part.getDisplayName(), part.getSlug());
        }
        if (imported > 0) log.info("Imported {} logged sets from Excel", imported);
        legRoutines();
    }

    /** The leg-day warm-ups and stretches, as Legs (Legs A) and Glutes (Legs B) exercises: see {@link LegRoutines}. */
    private void legRoutines() {
        List<MobilityItem> items = new ArrayList<>();
        legacy("mobility.xlsx").ifPresentOrElse(sheets -> {
            for (List<String> r : sheets.getOrDefault("Routines", List.of())) {
                if (Cells.str(r, 3).isEmpty()) continue;
                items.add(new MobilityItem(0, Cells.str(r, 1), Cells.str(r, 2), Cells.str(r, 3), Cells.str(r, 4), Cells.str(r, 5)));
            }
        }, () -> items.addAll(SeedData.mobility()));
        for (BodyPart part : List.of(BodyPart.LEGS, BodyPart.GLUTES)) {
            List<Exercise> warm = new ArrayList<>(), stretch = new ArrayList<>();
            for (MobilityItem i : items) {
                if (LegRoutines.partFor(i.routine()) != part) continue;
                Exercise e = LegRoutines.toExercise(i.routine(), i.phase(), i.name(), i.dose(), i.notes());
                (LegRoutines.isWarmUp(i.phase()) ? warm : stretch).add(e);
            }
            db.sql("update exercise set position = position + ? where body_part = ?").params(warm.size(), part.name()).update();
            int max = db.sql("select coalesce(max(position), 0) from exercise where body_part = ?")
                    .param(part.name()).query(Integer.class).single();
            int pos = 1;
            for (Exercise e : warm) workouts.insertExercise(part, e, pos++);
            pos = max + 1;
            for (Exercise e : stretch) workouts.insertExercise(part, e, pos++);
        }
    }

    private void diet() {
        var sheets = legacy("diet.xlsx");
        if (sheets.isEmpty()) {
            int pos = 1;
            for (DietItem i : SeedData.dietPlan()) diet.insertItem(i, pos++);
            return;
        }
        Map<Integer, Integer> ids = new HashMap<>();
        int pos = 1;
        for (List<String> r : sheets.get().getOrDefault("Diet Plan", List.of())) {
            if (Cells.str(r, 2).isEmpty()) continue;
            DietItem i = new DietItem(0, Cells.str(r, 1), Cells.str(r, 2), Cells.str(r, 3), Cells.integer(r, 4),
                    Cells.decimal(r, 5), Cells.decimal(r, 6), Cells.decimal(r, 7));
            ids.put(Cells.integer(r, 0), diet.insertItem(i, pos++));
        }
        for (List<String> r : sheets.get().getOrDefault("Daily Log", List.of())) {
            LocalDate date = Cells.date(r, 0);
            if (date == null) continue;
            Integer itemId = ids.get(Cells.integer(r, 1)); // negative (extra) ids map to null
            diet.insertLog(date, itemId, Cells.str(r, 2), Cells.str(r, 3), Cells.integer(r, 4),
                    Cells.decimal(r, 5), Cells.decimal(r, 6), Cells.decimal(r, 7));
        }
        log.info("Imported diet plan and log from diet.xlsx");
    }

    private void weighIns() {
        legacy("bodyweight.xlsx").ifPresent(sheets -> {
            // Keep the last reading of each week (the app now stores one per week).
            Map<LocalDate, List<String>> perWeek = new TreeMap<>();
            for (List<String> r : sheets.getOrDefault("Weigh-ins", List.of())) {
                LocalDate date = Cells.date(r, 0);
                if (date == null || Cells.decimal(r, 1) <= 0) continue;
                perWeek.merge(WeightService.weekStart(date), r,
                        (a, b) -> Cells.date(a, 0).isAfter(Cells.date(b, 0)) ? a : b);
            }
            perWeek.values().forEach(r -> weights.log(Cells.date(r, 0), Cells.decimal(r, 1), Cells.str(r, 2)));
            log.info("Imported {} weekly weigh-ins from bodyweight.xlsx", perWeek.size());
        });
    }
}
