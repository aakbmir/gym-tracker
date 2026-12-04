package com.gymtracker.repository;

import com.gymtracker.model.MobilityItem;
import com.gymtracker.storage.Cells;
import com.gymtracker.storage.ExcelStore;
import com.gymtracker.storage.SheetData;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * data/mobility.xlsx: "Routines" (ID, Routine, Phase, Item, Dose, Notes) and
 * "Daily Log" (Date, Item ID, Routine, Item) with one row per ticked item.
 */
@Repository
public class MobilityRepository {

    static final String ROUTINES = "Routines";
    static final String LOG = "Daily Log";
    private static final List<String> ROUTINE_HEADERS = List.of("ID", "Routine", "Phase", "Item", "Dose", "Notes");
    private static final List<String> LOG_HEADERS = List.of("Date", "Item ID", "Routine", "Item");

    public record Done(LocalDate date, int itemId, String routine, String name) {}
    public record Book(List<MobilityItem> items, List<Done> log) {}

    private final ExcelStore store;
    private final Path file;

    public MobilityRepository(ExcelStore store, @Value("${gymtracker.data-dir:data}") String dataDir) {
        this.store = store;
        this.file = Path.of(dataDir).resolve("mobility.xlsx");
    }

    @PostConstruct
    void createIfMissing() throws IOException {
        if (!Files.exists(file)) {
            Files.createDirectories(file.toAbsolutePath().getParent());
            save(new Book(seed(), new ArrayList<>()));
        }
    }

    public Book load() {
        var sheets = store.read(file);
        List<MobilityItem> items = new ArrayList<>();
        for (List<String> r : sheets.getOrDefault(ROUTINES, List.of())) {
            if (Cells.str(r, 3).isEmpty()) continue;
            items.add(new MobilityItem(Cells.integer(r, 0), Cells.str(r, 1), Cells.str(r, 2), Cells.str(r, 3),
                    Cells.str(r, 4), Cells.str(r, 5)));
        }
        List<Done> log = new ArrayList<>();
        for (List<String> r : sheets.getOrDefault(LOG, List.of())) {
            var date = Cells.date(r, 0);
            if (date != null) log.add(new Done(date, Cells.integer(r, 1), Cells.str(r, 2), Cells.str(r, 3)));
        }
        return new Book(items, log);
    }

    public void save(Book book) {
        List<List<Object>> itemRows = book.items().stream()
                .map(i -> List.<Object>of(i.id(), i.routine(), i.phase(), i.name(), i.dose(), i.notes()))
                .toList();
        List<List<Object>> logRows = book.log().stream()
                .sorted(Comparator.comparing(Done::date).thenComparingInt(Done::itemId))
                .map(d -> List.<Object>of(d.date().toString(), d.itemId(), d.routine(), d.name()))
                .toList();
        store.write(file, List.of(new SheetData(ROUTINES, ROUTINE_HEADERS, itemRows),
                new SheetData(LOG, LOG_HEADERS, logRows)));
    }

    /** Leg-day routines from the lean-bulk context file. */
    static List<MobilityItem> seed() {
        String a = "Legs A", b = "Legs B", w = "Warm-up", f = "Flexibility";
        String[][] rows = {
                {a, w, "Bike", "3 min", ""},
                {a, w, "Half-kneeling hip flexor stretch", "30 s / side", ""},
                {a, w, "Knee-to-wall ankle rocks", "10 / side", ""},
                {a, w, "Bodyweight Cossack squat", "6 / side", ""},
                {a, w, "Goblet squat hold", "2 × 20 s", ""},
                {a, f, "Couch stretch", "2 × 60 s / side", ""},
                {a, f, "Deep squat hold", "2 × 45 s", ""},
                {a, f, "Frog stretch", "2 × 60 s", "Alt: butterfly stretch"},
                {a, f, "Straight-knee wall calf stretch", "2 × 45 s / side", ""},
                {b, w, "Bike", "3 min", ""},
                {b, w, "Leg swings", "10 each direction", ""},
                {b, w, "90/90 hip switches", "8 / side", ""},
                {b, w, "Glute bridge with posterior tilt", "× 12", ""},
                {b, w, "Hip hinge drill", "× 10", ""},
                {b, f, "Supine strap hamstring stretch", "2 × 60 s / side", ""},
                {b, f, "Pigeon stretch", "2 × 60 s / side", "Alt: figure-4 stretch"},
                {b, f, "Half-kneeling hip flexor stretch", "2 × 60 s / side", ""},
                {b, f, "Bent-knee wall calf stretch", "2 × 45 s / side", ""},
                {b, f, "Child's pose", "60 s", ""},
        };
        List<MobilityItem> items = new ArrayList<>();
        for (int i = 0; i < rows.length; i++) {
            String[] r = rows[i];
            items.add(new MobilityItem(i + 1, r[0], r[1], r[2], r[3], r[4]));
        }
        return items;
    }
}
