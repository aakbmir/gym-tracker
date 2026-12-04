package com.gymtracker.repository;

import com.gymtracker.model.DietItem;
import com.gymtracker.model.DietLogEntry;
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

/** data/diet.xlsx with sheets "Diet Plan" (the meal plan) and "Daily Log" (what was eaten). */
@Repository
public class DietRepository {

    static final String PLAN = "Diet Plan";
    static final String LOG = "Daily Log";
    private static final List<String> PLAN_HEADERS =
            List.of("ID", "Meal", "Food", "Quantity", "Calories (kcal)", "Protein (g)", "Carbs (g)", "Fat (g)");
    private static final List<String> LOG_HEADERS =
            List.of("Date", "Item ID", "Meal", "Food", "Calories (kcal)", "Protein (g)", "Carbs (g)", "Fat (g)");

    public record DietBook(List<DietItem> plan, List<DietLogEntry> log) {}

    private final ExcelStore store;
    private final Path file;

    public DietRepository(ExcelStore store, @Value("${gymtracker.data-dir:data}") String dataDir) {
        this.store = store;
        this.file = Path.of(dataDir).resolve("diet.xlsx");
    }

    @PostConstruct
    void createIfMissing() throws IOException {
        if (!Files.exists(file)) {
            Files.createDirectories(file.toAbsolutePath().getParent());
            save(new DietBook(SeedData.dietPlan(), new ArrayList<>()));
        }
    }

    public DietBook load() {
        var sheets = store.read(file);
        List<DietItem> plan = new ArrayList<>();
        for (List<String> r : sheets.getOrDefault(PLAN, List.of())) {
            if (Cells.str(r, 2).isEmpty()) continue;
            plan.add(new DietItem(Cells.integer(r, 0), Cells.str(r, 1), Cells.str(r, 2), Cells.str(r, 3),
                    Cells.integer(r, 4), Cells.decimal(r, 5), Cells.decimal(r, 6), Cells.decimal(r, 7)));
        }
        List<DietLogEntry> log = new ArrayList<>();
        for (List<String> r : sheets.getOrDefault(LOG, List.of())) {
            var date = Cells.date(r, 0);
            if (date == null) continue;
            log.add(new DietLogEntry(date, Cells.integer(r, 1), Cells.str(r, 2), Cells.str(r, 3),
                    Cells.integer(r, 4), Cells.decimal(r, 5), Cells.decimal(r, 6), Cells.decimal(r, 7)));
        }
        return new DietBook(plan, log);
    }

    public void save(DietBook book) {
        List<List<Object>> planRows = book.plan().stream()
                .map(i -> List.<Object>of(i.id(), i.meal(), i.food(), i.quantity() == null ? "" : i.quantity(),
                        i.calories(), i.protein(), i.carbs(), i.fat()))
                .toList();
        List<List<Object>> logRows = book.log().stream()
                .sorted(Comparator.comparing(DietLogEntry::date))
                .map(e -> List.<Object>of(e.date().toString(), e.itemId(), e.meal(), e.food(),
                        e.calories(), e.protein(), e.carbs(), e.fat()))
                .toList();
        store.write(file, List.of(new SheetData(PLAN, PLAN_HEADERS, planRows),
                new SheetData(LOG, LOG_HEADERS, logRows)));
    }
}
