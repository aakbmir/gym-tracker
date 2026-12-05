package com.gymtracker.service;

import com.gymtracker.model.MobilityItem;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/** Leg-day warm-up and flexibility checklists (tables mobility_item, mobility_log). */
@Service
@Transactional(readOnly = true)
public class MobilityService {

    private final JdbcClient db;

    public MobilityService(JdbcClient db) {
        this.db = db;
    }

    /** Routine names in order, e.g. [Legs A, Legs B]. */
    public List<String> routines() {
        return db.sql("select routine from mobility_item group by routine order by min(position)")
                .query(String.class).list();
    }

    /** Tuesday is Legs A, Friday is Legs B; other days default to the first routine. */
    public String defaultRoutine(LocalDate date) {
        List<String> all = routines();
        if (all.isEmpty()) return "";
        if (date.getDayOfWeek() == DayOfWeek.FRIDAY && all.size() > 1) return all.get(1);
        return all.get(0);
    }

    public List<MobilityItem> items() {
        return db.sql("select id, routine, phase, name, dose, notes from mobility_item order by position, id")
                .query(MobilityItem.class).list();
    }

    /** Phase (Warm-up, Flexibility) -> items of the routine, in order. */
    public Map<String, List<MobilityItem>> checklist(String routine) {
        return items().stream().filter(i -> i.routine().equalsIgnoreCase(routine))
                .collect(Collectors.groupingBy(MobilityItem::phase, LinkedHashMap::new, Collectors.toList()));
    }

    public Set<Integer> done(LocalDate date) {
        return new HashSet<>(db.sql("select item_id from mobility_log where log_date = ?").param(date)
                .query(Integer.class).list());
    }

    /** @return {done, total} for the item's routine on that date */
    @Transactional
    public int[] setDone(LocalDate date, int itemId, boolean done) {
        MobilityItem item = items().stream().filter(i -> i.id() == itemId).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No checklist item " + itemId));
        db.sql("delete from mobility_log where log_date = ? and item_id = ?").params(date, itemId).update();
        if (done) markDone(date, itemId);
        int total = db.sql("select count(*) from mobility_item where routine = ?").param(item.routine())
                .query(Integer.class).single();
        int count = db.sql("""
                        select count(*) from mobility_log l join mobility_item i on i.id = l.item_id
                        where l.log_date = ? and i.routine = ?""")
                .params(date, item.routine()).query(Integer.class).single();
        return new int[]{count, total};
    }

    @Transactional
    public void markDone(LocalDate date, int itemId) {
        db.sql("insert into mobility_log (log_date, item_id) values (?, ?)").params(date, itemId).update();
    }

    @Transactional
    public int insertItem(MobilityItem i, int position) {
        var keys = new GeneratedKeyHolder();
        db.sql("insert into mobility_item (routine, phase, name, dose, notes, position) values (?, ?, ?, ?, ?, ?)")
                .params(i.routine(), i.phase(), i.name(), i.dose(), i.notes(), position)
                .update(keys, "id");
        return Objects.requireNonNull(keys.getKey()).intValue();
    }
}
