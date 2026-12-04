package com.gymtracker.model;

public record DietItemForm(String meal, String food, String quantity, Integer calories,
                           Double protein, Double carbs, Double fat) {
}
