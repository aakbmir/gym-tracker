package com.gymtracker.service;

import com.gymtracker.model.*;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/** Diet plan CRUD and the daily ticks (tables diet_item, diet_log). */
@Service
@Transactional(readOnly = true)
public class DietService {

    private static final String LOG_SELECT =
            "select id, log_date, item_id, component, meal, food, quantity, calories, protein, carbs, fat from diet_log ";
    private static final RowMapper<DietLogEntry> LOG_MAPPER = (rs, i) -> new DietLogEntry(
            rs.getInt("id"), rs.getObject("log_date", LocalDate.class), (Integer) rs.getObject("item_id", Integer.class),
            (Integer) rs.getObject("component", Integer.class), rs.getString("meal"), rs.getString("food"),
            rs.getString("quantity"), rs.getInt("calories"),
            rs.getDouble("protein"), rs.getDouble("carbs"), rs.getDouble("fat"));

    private final JdbcClient db;
    private final NutritionService nutrition;

    public DietService(JdbcClient db, NutritionService nutrition) {
        this.db = db;
        this.nutrition = nutrition;
    }

    /**
     * The separate foods of a plan item ("3 eggs (150 g)", "oats 50 g", ...), each with its share of the item's
     * calories and macros so they add up to the item. Items the nutrition table can't split stay one food.
     */
    public List<PlanFood> foods(DietItem item) {
        NutritionService.Estimate e = nutrition.estimate(item.food(), item.quantity());
        if (!e.complete() || e.lines().size() < 2) {
            String base = e.complete() ? e.lines().get(0).food() : item.food();
            return List.of(new PlanFood(item.id(), 0, item.meal(), item.food(), item.quantity(), base,
                    item.calories(), item.protein(), item.carbs(), item.fat()));
        }
        var lines = e.lines();
        int n = lines.size();
        int[] kcal = shareInt(item.calories(), lines.stream().mapToDouble(l -> l.calories()).toArray());
        double[] weights = lines.stream().mapToDouble(l -> l.calories()).toArray();
        double[] p = share(item.protein(), lines.stream().mapToDouble(NutritionService.Line::protein).toArray(), weights);
        double[] c = share(item.carbs(), lines.stream().mapToDouble(NutritionService.Line::carbs).toArray(), weights);
        double[] f = share(item.fat(), lines.stream().mapToDouble(NutritionService.Line::fat).toArray(), weights);
        List<PlanFood> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            var l = lines.get(i);
            out.add(new PlanFood(item.id(), i, item.meal(), l.food(), capitalise(l.text()), l.food(), kcal[i], p[i], c[i], f[i]));
        }
        return out;
    }

    /** Foods of every plan item, by item id. */
    public Map<Integer, List<PlanFood>> foodsByItem() {
        Map<Integer, List<PlanFood>> out = new LinkedHashMap<>();
        for (DietItem i : plan()) out.put(i.id(), foods(i));
        return out;
    }

    private List<PlanFood> foodsOf(int itemId) {
        DietItem item = plan().stream().filter(i -> i.id() == itemId).findFirst()
                .orElseThrow(() -> new NotFoundException("No diet item " + itemId));
        return foods(item);
    }

    /** Splits {@code total} by the given parts; the last part takes the rounding so the sum is exact. */
    private static int[] shareInt(int total, double[] parts) {
        double sum = Arrays.stream(parts).sum();
        int[] out = new int[parts.length];
        int used = 0;
        for (int i = 0; i < parts.length - 1; i++) {
            out[i] = (int) Math.round(sum > 0 ? total * parts[i] / sum : (double) total / parts.length);
            used += out[i];
        }
        out[parts.length - 1] = total - used;
        return out;
    }

    private static double[] share(double total, double[] parts, double[] fallbackWeights) {
        double sum = Arrays.stream(parts).sum();
        double[] w = sum > 0 ? parts : fallbackWeights;
        double wsum = Arrays.stream(w).sum();
        double[] out = new double[parts.length];
        double used = 0;
        for (int i = 0; i < parts.length - 1; i++) {
            out[i] = round1(wsum > 0 ? total * w[i] / wsum : total / parts.length);
            used += out[i];
        }
        out[parts.length - 1] = round1(total - used);
        return out;
    }

    private static double round1(double d) { return Math.round(d * 10) / 10.0; }

    private static String capitalise(String s) {
        return s == null || s.isEmpty() ? "" : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    public List<DietItem> plan() {
        return db.sql("select id, meal, food, quantity, calories, protein, carbs, fat from diet_item order by position, id")
                .query(DietItem.class).list();
    }

    /** Plan items grouped by meal, meals in plan order. */
    public Map<String, List<DietItem>> planByMeal() {
        return plan().stream()
                .collect(Collectors.groupingBy(DietItem::meal, LinkedHashMap::new, Collectors.toList()));
    }

    public DietDay day(LocalDate date) {
        List<DietItem> plan = plan();
        List<DietLogEntry> eaten = db.sql(LOG_SELECT + "where log_date = ? order by id").param(date)
                .query(LOG_MAPPER).list();
        Map<String, DietLogEntry> taken = new HashMap<>();
        Map<Integer, Integer> foodCount = new HashMap<>();
        for (DietLogEntry e : eaten) {
            if (e.isExtra()) continue;
            if (e.component() != null) {
                taken.put(e.itemId() + ":" + e.component(), e);
            } else {
                // Logged before foods could be ticked separately: the whole item counts as eaten.
                int n = foodCount.computeIfAbsent(e.itemId(), id -> plan.stream().filter(i -> i.id() == id)
                        .findFirst().map(i -> foods(i).size()).orElse(1));
                for (int k = 0; k < n; k++) taken.put(e.itemId() + ":" + k, e);
            }
        }
        List<DietLogEntry> extras = eaten.stream().filter(DietLogEntry::isExtra).toList();
        return new DietDay(date, taken, eaten, extras,
                plan.stream().mapToInt(DietItem::calories).sum(),
                plan.stream().mapToDouble(DietItem::protein).sum(),
                plan.stream().mapToDouble(DietItem::carbs).sum(),
                plan.stream().mapToDouble(DietItem::fat).sum());
    }

    /** Ticks or unticks the whole plan item (all its foods). */
    @Transactional
    public DietDay setTaken(LocalDate date, int itemId, boolean taken) {
        return setFoodTaken(date, itemId, null, taken);
    }

    /** Ticks or unticks one food of a plan item ({@code component} null = all of the item's foods). */
    @Transactional
    public DietDay setFoodTaken(LocalDate date, int itemId, Integer component, boolean taken) {
        List<PlanFood> foods = foodsOf(itemId);
        splitWholeItemLog(date, itemId, foods);
        for (PlanFood f : foods) {
            if (component != null && f.index() != component) continue;
            db.sql("delete from diet_log where log_date = ? and item_id = ? and component = ?")
                    .params(date, itemId, f.index()).update();
            if (taken) insertFood(date, f, f.quantity(), f.calories(), f.protein(), f.carbs(), f.fat());
        }
        return day(date);
    }

    /**
     * Records that a plan food was eaten in a different amount today, e.g. "2 eggs" instead of "3 eggs (150 g)".
     * The plan itself is not changed. A blank amount goes back to the planned one.
     */
    @Transactional
    public DietDay changeFood(LocalDate date, int itemId, int component, String quantity) {
        List<PlanFood> foods = foodsOf(itemId);
        PlanFood f = foods.stream().filter(x -> x.index() == component).findFirst()
                .orElseThrow(() -> new NotFoundException("No such food in the plan"));
        splitWholeItemLog(date, itemId, foods);
        db.sql("delete from diet_log where log_date = ? and item_id = ? and component = ?").params(date, itemId, component).update();
        String q = quantity == null ? "" : quantity.trim();
        if (q.isEmpty() || q.equalsIgnoreCase(f.quantity())) {
            insertFood(date, f, f.quantity(), f.calories(), f.protein(), f.carbs(), f.fat());
        } else {
            NutritionService.Estimate e = nutrition.estimate(f.baseFood(), q);
            if (!e.complete()) {
                throw new IllegalArgumentException("Couldn't work out \"" + q + "\" for " + f.label()
                        + ". Try an amount like \"100 g\" or \"2\".");
            }
            insertFood(date, f, q, e.calories(), e.protein(), e.carbs(), e.fat());
        }
        return day(date);
    }

    /** A whole-item log from before foods were ticked separately becomes one log per food. */
    private void splitWholeItemLog(LocalDate date, int itemId, List<PlanFood> foods) {
        int removed = db.sql("delete from diet_log where log_date = ? and item_id = ? and component is null")
                .params(date, itemId).update();
        if (removed > 0) {
            for (PlanFood f : foods) insertFood(date, f, f.quantity(), f.calories(), f.protein(), f.carbs(), f.fat());
        }
    }

    private void insertFood(LocalDate date, PlanFood f, String quantity, int kcal, double p, double c, double fat) {
        insertLog(date, f.itemId(), f.index(), f.meal(), f.label(), quantity, kcal, p, c, fat);
    }

    @Transactional
    public void addExtra(LocalDate date, String meal, String food, String quantity, int calories,
                         double protein, double carbs, double fat) {
        if (food == null || food.isBlank()) throw new IllegalArgumentException("Food name is required");
        insertLog(date, null, null, blankTo(meal, "Extra"), food.trim(), quantity == null ? "" : quantity.trim(),
                calories, protein, carbs, fat);
    }

    /** Used by the importer of the old Excel files: a whole plan item or an extra. */
    @Transactional
    public void insertLog(LocalDate date, Integer itemId, String meal, String food, int calories,
                          double protein, double carbs, double fat) {
        insertLog(date, itemId, null, meal, food, "", calories, protein, carbs, fat);
    }

    @Transactional
    public void insertLog(LocalDate date, Integer itemId, Integer component, String meal, String food, String quantity,
                          int calories, double protein, double carbs, double fat) {
        db.sql("""
                        insert into diet_log (log_date, item_id, component, meal, food, quantity, calories, protein, carbs, fat)
                        values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(date, itemId, component, meal, food, quantity, calories, protein, carbs, fat).update();
    }

    @Transactional
    public void removeLogEntry(LocalDate date, int logId) {
        db.sql("delete from diet_log where id = ? and log_date = ?").params(logId, date).update();
    }

    /** Daily totals of what was eaten between two dates (inclusive); days with nothing logged are left out. */
    public List<DietDayTotal> totalsBetween(LocalDate from, LocalDate to) {
        return db.sql("""
                        select log_date, sum(calories) as kcal, sum(protein) as p, sum(carbs) as c, sum(fat) as f, count(*) as n
                        from diet_log where log_date between ? and ? group by log_date order by log_date""")
                .params(from, to)
                .query((rs, i) -> new DietDayTotal(rs.getObject("log_date", LocalDate.class), rs.getInt("kcal"),
                        rs.getDouble("p"), rs.getDouble("c"), rs.getDouble("f"), rs.getInt("n")))
                .list();
    }

    /** The first day anything was logged, if any. */
    public Optional<LocalDate> firstLogDate() {
        return db.sql("select log_date from diet_log order by log_date limit 1").query(LocalDate.class).optional();
    }

    public Map<LocalDate, Integer> caloriesBetween(LocalDate from, LocalDate to) {
        Map<LocalDate, Integer> out = new TreeMap<>();
        db.sql("select log_date, sum(calories) as kcal from diet_log where log_date between ? and ? group by log_date")
                .params(from, to)
                .query(rs -> { out.put(rs.getObject("log_date", LocalDate.class), rs.getInt("kcal")); });
        return out;
    }

    // ---------- plan CRUD ----------

    @Transactional
    public int addItem(DietItemForm form) {
        DietItem i = toItem(0, form);
        int position = db.sql("select coalesce(max(position), 0) + 1 from diet_item").query(Integer.class).single();
        return insertItem(i, position);
    }

    @Transactional
    public int insertItem(DietItem i, int position) {
        var keys = new GeneratedKeyHolder();
        db.sql("""
                        insert into diet_item (meal, food, quantity, calories, protein, carbs, fat, position)
                        values (?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(i.meal(), i.food(), i.quantity() == null ? "" : i.quantity(), i.calories(),
                        i.protein(), i.carbs(), i.fat(), position)
                .update(keys, "id");
        return Objects.requireNonNull(keys.getKey()).intValue();
    }

    @Transactional
    public void updateItem(int id, DietItemForm form) {
        DietItem i = toItem(id, form);
        db.sql("""
                        update diet_item set meal = ?, food = ?, quantity = ?, calories = ?, protein = ?, carbs = ?, fat = ?
                        where id = ?""")
                .params(i.meal(), i.food(), i.quantity(), i.calories(), i.protein(), i.carbs(), i.fat(), id).update();
    }

    /** Removes the item from the plan; days it was ticked keep their calories (as off-plan food). */
    @Transactional
    public void deleteItem(int id) {
        db.sql("delete from diet_item where id = ?").param(id).update();
    }

    private static DietItem toItem(int id, DietItemForm f) {
        if (f.food() == null || f.food().isBlank()) throw new IllegalArgumentException("Food name is required");
        return new DietItem(id, blankTo(f.meal(), "Other"), f.food().trim(),
                f.quantity() == null ? "" : f.quantity().trim(),
                f.calories() == null ? 0 : f.calories(), nz(f.protein()), nz(f.carbs()), nz(f.fat()));
    }

    private static double nz(Double d) {
        return d == null ? 0 : d;
    }

    private static String blankTo(String s, String fallback) {
        return s == null || s.isBlank() ? fallback : s.trim();
    }
}
