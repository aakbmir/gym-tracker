package com.gymtracker.model;

/** Form data for creating or editing an exercise. */
public record ExerciseForm(String name, String equipment, Integer targetSets, String targetReps, String notes) {
}
