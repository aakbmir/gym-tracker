package com.gymtracker.model;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Diet status of one calendar day.
 *
 * @param taken  ticked plan foods by {@link PlanFood#key()} (the log entry holds what was actually eaten)
 * @param extras food added that day that is not in the plan
 */
public record DietDay(LocalDate date, Map<String, DietLogEntry> taken, List<DietLogEntry> eaten,
                      List<DietLogEntry> extras, int plannedCalories, double plannedProtein,
                      double plannedCarbs, double plannedFat) {

    public int consumedCalories() { return eaten.stream().mapToInt(DietLogEntry::calories).sum(); }
    public double consumedProtein() { return eaten.stream().mapToDouble(DietLogEntry::protein).sum(); }
    public double consumedCarbs() { return eaten.stream().mapToDouble(DietLogEntry::carbs).sum(); }
    public double consumedFat() { return eaten.stream().mapToDouble(DietLogEntry::fat).sum(); }

    public int percent() {
        if (plannedCalories <= 0) return 0;
        return (int) Math.min(100, Math.round(consumedCalories() * 100.0 / plannedCalories));
    }

    public boolean isTaken(PlanFood f) { return taken.containsKey(f.key()); }

    /** What was logged for this plan food (null if not ticked). */
    public DietLogEntry logged(PlanFood f) { return taken.get(f.key()); }

    /** True when the food was eaten in a different amount than planned. */
    public boolean isChanged(PlanFood f) {
        DietLogEntry e = taken.get(f.key());
        return e != null && !e.quantity().isBlank() && !e.quantity().equals(f.quantity());
    }

    /** True if any food of the plan item is ticked. */
    public boolean isTaken(int itemId) {
        return taken.keySet().stream().anyMatch(k -> k.startsWith(itemId + ":"));
    }

    public List<DietLogEntry> extrasFor(String meal) {
        return extras.stream().filter(e -> e.meal().equals(meal)).toList();
    }
}
