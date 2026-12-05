package com.gymtracker.model;

/**
 * One food of a diet-plan item, e.g. "3 eggs (150 g)" of "Eggs, spinach, oats & whey". Its share of the item's
 * calories and macros is used, so the foods of an item add up to the item's planned numbers.
 *
 * @param baseFood the food's name in the nutrition table ("Egg"), used to recalculate a changed amount
 */
public record PlanFood(
        int itemId,
        int index,
        String meal,
        String label,
        String quantity,
        String baseFood,
        int calories,
        double protein,
        double carbs,
        double fat) {
    public String key() {
        return itemId + ":" + index;
    }
}
