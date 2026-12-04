package com.gymtracker.repository;

import com.gymtracker.model.WeighIn;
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

/** data/bodyweight.xlsx with one sheet, "Weigh-ins": Date | Weight (kg) | Notes. */
@Repository
public class WeightRepository {

    static final String SHEET = "Weigh-ins";
    private static final List<String> HEADERS = List.of("Date", "Weight (kg)", "Notes");

    private final ExcelStore store;
    private final Path file;

    public WeightRepository(ExcelStore store, @Value("${gymtracker.data-dir:data}") String dataDir) {
        this.store = store;
        this.file = Path.of(dataDir).resolve("bodyweight.xlsx");
    }

    @PostConstruct
    void createIfMissing() throws IOException {
        if (!Files.exists(file)) {
            Files.createDirectories(file.toAbsolutePath().getParent());
            save(new ArrayList<>());
        }
    }

    public List<WeighIn> load() {
        List<WeighIn> out = new ArrayList<>();
        for (List<String> r : store.read(file).getOrDefault(SHEET, List.of())) {
            var date = Cells.date(r, 0);
            double w = Cells.decimal(r, 1);
            if (date != null && w > 0) out.add(new WeighIn(date, w, Cells.str(r, 2)));
        }
        out.sort(Comparator.comparing(WeighIn::date));
        return out;
    }

    public void save(List<WeighIn> weighIns) {
        List<List<Object>> rows = weighIns.stream()
                .sorted(Comparator.comparing(WeighIn::date))
                .map(w -> List.<Object>of(w.date().toString(), w.weight(), w.notes() == null ? "" : w.notes()))
                .toList();
        store.write(file, List.of(new SheetData(SHEET, HEADERS, rows)));
    }
}
