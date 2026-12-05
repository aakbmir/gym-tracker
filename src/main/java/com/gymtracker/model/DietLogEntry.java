package com.gymtracker.model;

import java.time.LocalDate;

/**
 * A food that was eaten on a given day. {@code itemId} is the diet-plan item, or null for
 * off-plan food. Calories and macros are copied so later plan edits do not rewrite history.
 */
public record DietLogEntry(int id, LocalDate date, Integer itemId, String meal, String food, int calories,
                           double protein, double carbs, double fat) {
    public boolean isExtra() { return itemId == null; }
}
