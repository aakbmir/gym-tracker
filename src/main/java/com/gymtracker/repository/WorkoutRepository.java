package com.gymtracker.repository;

import com.gymtracker.model.BodyPart;
import com.gymtracker.model.Exercise;
import com.gymtracker.model.SetEntry;
import com.gymtracker.storage.Cells;
import com.gymtracker.storage.ExcelStore;
import com.gymtracker.storage.SheetData;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * One workbook per body part, e.g. data/chest.xlsx, with two sheets:
 * "Exercises" (the library) and "Workout Log" (every set ever logged).
 */
@Repository
public class WorkoutRepository {

    static final String EXERCISES = "Exercises";
    static final String LOG = "Workout Log";
    private static final List<String> EXERCISE_HEADERS =
            List.of("ID", "Exercise", "Equipment", "Target Sets", "Target Reps", "Notes");
    private static final List<String> LOG_HEADERS =
            List.of("Date", "Exercise ID", "Exercise", "Set", "Reps", "Weight (kg)", "Notes");

    private final ExcelStore store;
    private final Path dataDir;

    public WorkoutRepository(ExcelStore store, @Value("${gymtracker.data-dir:data}") String dataDir) {
        this.store = store;
        this.dataDir = Path.of(dataDir);
    }

    @PostConstruct
    void createMissingFiles() throws IOException {
        Files.createDirectories(dataDir);
        for (BodyPart part : BodyPart.values()) {
            if (!Files.exists(fileFor(part))) {
                save(new BodyPartBook(part, SeedData.exercises(part), new ArrayList<>()));
            }
        }
    }

    public Path fileFor(BodyPart part) {
        return dataDir.resolve(part.getSlug() + ".xlsx");
    }

    public BodyPartBook load(BodyPart part) {
        var sheets = store.read(fileFor(part));
        List<Exercise> exercises = new ArrayList<>();
        for (List<String> r : sheets.getOrDefault(EXERCISES, List.of())) {
            if (Cells.str(r, 1).isEmpty()) continue;
            exercises.add(new Exercise(Cells.integer(r, 0), Cells.str(r, 1), Cells.str(r, 2),
                    Cells.integer(r, 3), Cells.str(r, 4), Cells.str(r, 5)));
        }
        List<SetEntry> log = new ArrayList<>();
        for (List<String> r : sheets.getOrDefault(LOG, List.of())) {
            var date = Cells.date(r, 0);
            if (date == null) continue;
            log.add(new SetEntry(date, Cells.integer(r, 1), Cells.str(r, 2), Cells.integer(r, 3),
                    Cells.integer(r, 4), Cells.decimal(r, 5), Cells.str(r, 6)));
        }
        return new BodyPartBook(part, exercises, log);
    }

    public void save(BodyPartBook book) {
        List<List<Object>> exerciseRows = book.exercises().stream()
                .map(e -> List.<Object>of(e.id(), e.name(), nz(e.equipment()), e.targetSets(),
                        nz(e.targetReps()), nz(e.notes())))
                .toList();
        List<List<Object>> logRows = book.log().stream()
                .sorted(Comparator.comparing(SetEntry::date)
                        .thenComparingInt(SetEntry::exerciseId)
                        .thenComparingInt(SetEntry::setNumber))
                .map(s -> List.<Object>of(s.date().toString(), s.exerciseId(), s.exerciseName(),
                        s.setNumber(), s.reps(), s.weight(), nz(s.notes())))
                .toList();
        store.write(fileFor(book.part()), List.of(
                new SheetData(EXERCISES, EXERCISE_HEADERS, exerciseRows),
                new SheetData(LOG, LOG_HEADERS, logRows)));
    }

    private static String nz(String s) {
        return Objects.requireNonNullElse(s, "");
    }
}
