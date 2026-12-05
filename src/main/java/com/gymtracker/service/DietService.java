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
            "select id, log_date, item_id, meal, food, calories, protein, carbs, fat from diet_log ";
    private static final RowMapper<DietLogEntry> LOG_MAPPER = (rs, i) -> new DietLogEntry(
            rs.getInt("id"), rs.getObject("log_date", LocalDate.class), (Integer) rs.getObject("item_id", Integer.class),
            rs.getString("meal"), rs.getString("food"), rs.getInt("calories"),
            rs.getDouble("protein"), rs.getDouble("carbs"), rs.getDouble("fat"));

    private final JdbcClient db;

    public DietService(JdbcClient db) {
        this.db = db;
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
        Set<Integer> taken = eaten.stream().filter(e -> !e.isExtra()).map(DietLogEntry::itemId)
                .collect(Collectors.toSet());
        List<DietLogEntry> extras = eaten.stream().filter(DietLogEntry::isExtra).toList();
        return new DietDay(date, taken, eaten, extras,
                plan.stream().mapToInt(DietItem::calories).sum(),
                plan.stream().mapToDouble(DietItem::protein).sum(),
                plan.stream().mapToDouble(DietItem::carbs).sum(),
                plan.stream().mapToDouble(DietItem::fat).sum());
    }

    @Transactional
    public DietDay setTaken(LocalDate date, int itemId, boolean taken) {
        db.sql("delete from diet_log where log_date = ? and item_id = ?").params(date, itemId).update();
        if (taken) {
            DietItem item = plan().stream().filter(i -> i.id() == itemId).findFirst()
                    .orElseThrow(() -> new NotFoundException("No diet item " + itemId));
            insertLog(date, itemId, item.meal(), item.food(), item.calories(), item.protein(), item.carbs(), item.fat());
        }
        return day(date);
    }

    @Transactional
    public void addExtra(LocalDate date, String meal, String food, int calories,
                         double protein, double carbs, double fat) {
        if (food == null || food.isBlank()) throw new IllegalArgumentException("Food name is required");
        insertLog(date, null, blankTo(meal, "Extra"), food.trim(), calories, protein, carbs, fat);
    }

    @Transactional
    public void insertLog(LocalDate date, Integer itemId, String meal, String food, int calories,
                          double protein, double carbs, double fat) {
        db.sql("""
                        insert into diet_log (log_date, item_id, meal, food, calories, protein, carbs, fat)
                        values (?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(date, itemId, meal, food, calories, protein, carbs, fat).update();
    }

    @Transactional
    public void removeLogEntry(LocalDate date, int logId) {
        db.sql("delete from diet_log where id = ? and log_date = ?").params(logId, date).update();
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
