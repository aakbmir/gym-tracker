package com.gymtracker.model;

/**
 * Diet plan form. Calories and macros are worked out from food + quantity unless {@code manual} is ticked
 * (for packaged food the built-in table does not know).
 */
public record DietItemForm(
        String meal,
        String food,
        String quantity,
        Integer calories,
        Double protein,
        Double carbs,
        Double fat,
        Boolean manual,
        String mealTime) {

    public boolean isManual() {
        return Boolean.TRUE.equals(manual);
    }

    public DietItemForm withNutrition(int calories, double protein, double carbs, double fat) {
        return new DietItemForm(meal, food, quantity, calories, protein, carbs, fat, manual, mealTime);
    }
}
