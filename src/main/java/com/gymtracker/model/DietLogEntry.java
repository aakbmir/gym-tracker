package com.gymtracker.model;

import java.time.LocalDate;

/**
 * A food that was eaten on a given day. {@code itemId} is the diet-plan item, or null for food added that day.
 * {@code component} is which food of the plan item it is (null = the whole item). Calories and macros are
 * copied so later plan edits do not rewrite history.
 */
public record DietLogEntry(
        int id,
        LocalDate date,
        Integer itemId,
        Integer component,
        String meal,
        String food,
        String quantity,
        int calories,
        double protein,
        double carbs,
        double fat) {
    public boolean isExtra() {
        return itemId == null;
    }
}
