package com.gymtracker.model;

/** One item of the diet plan ("Diet Plan" sheet). Macros in grams. */
public record DietItem(int id, String meal, String food, String quantity, int calories,
                       double protein, double carbs, double fat) {
}
