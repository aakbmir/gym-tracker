package com.gymtracker.model;

/** One food item of the diet plan ("Diet Plan" sheet). */
public record DietItem(int id, String meal, String food, String quantity, int calories, double protein) {
}
