package com.gymtracker.model;

import java.time.LocalDate;

/**
 * A food that was eaten on a given day ("Daily Log" sheet). Plan items keep their plan id;
 * extra (off-plan) foods get a negative id. Calories and macros are copied so later plan
 * edits do not rewrite history.
 */
public record DietLogEntry(LocalDate date, int itemId, String meal, String food, int calories,
                           double protein, double carbs, double fat) {
    public boolean isExtra() { return itemId < 0; }
}
