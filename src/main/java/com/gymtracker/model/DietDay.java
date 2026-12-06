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
public record DietDay(
        LocalDate date,
        Map<String, DietLogEntry> taken,
        List<DietLogEntry> eaten,
        List<DietLogEntry> extras,
        int plannedCalories,
        double plannedProtein,
        double plannedCarbs,
        double plannedFat) {

    public int consumedCalories() {
        return eaten.stream().mapToInt(DietLogEntry::calories).sum();
    }

    public double consumedProtein() {
        return eaten.stream().mapToDouble(DietLogEntry::protein).sum();
    }

    public double consumedCarbs() {
        return eaten.stream().mapToDouble(DietLogEntry::carbs).sum();
    }

    public double consumedFat() {
        return eaten.stream().mapToDouble(DietLogEntry::fat).sum();
    }

    public int percent() {
        if (plannedCalories <= 0) return 0;
        return (int) Math.min(100, Math.round(consumedCalories() * 100.0 / plannedCalories));
    }

    public boolean isTaken(PlanFood food) {
        return taken.containsKey(food.key());
    }

    /** What was logged for this plan food (null if not ticked). */
    public DietLogEntry logged(PlanFood food) {
        return taken.get(food.key());
    }

    /** True when the food was eaten in a different amount than planned. */
    public boolean isChanged(PlanFood food) {
        DietLogEntry logEntry = taken.get(food.key());
        return logEntry != null
                && !logEntry.quantity().isBlank()
                && !logEntry.quantity().equals(food.quantity());
    }

    /** True if any food of the plan item is ticked. */
    public boolean isTaken(int itemId) {
        return taken.keySet().stream().anyMatch(key -> key.startsWith(itemId + ":"));
    }

    /** Food added on the day under a meal that is not in the plan (any more). */
    public List<DietLogEntry> extrasOutside(java.util.Collection<String> planMeals) {
        return extras.stream()
                .filter(extra -> !planMeals.contains(extra.meal()))
                .toList();
    }

    public List<DietLogEntry> extrasFor(String meal) {
        return extras.stream().filter(extra -> extra.meal().equals(meal)).toList();
    }
}
