package com.gymtracker.model;

/** One food of the diet plan, in a meal with an approximate time ("7:30 – 8:00 am"). Macros in grams. */
public record DietItem(
        int id,
        String meal,
        String mealTime,
        String food,
        String quantity,
        int calories,
        double protein,
        double carbs,
        double fat) {}
