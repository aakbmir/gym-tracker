package com.gymtracker.model;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Diet status of one calendar day. */
public record DietDay(LocalDate date, Set<Integer> takenIds, List<DietLogEntry> eaten,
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

    public boolean isTaken(int itemId) { return takenIds.contains(itemId); }
}
