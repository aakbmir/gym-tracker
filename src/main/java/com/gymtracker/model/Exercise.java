package com.gymtracker.model;

/** One exercise in a body part's library ("Exercises" sheet). */
public record Exercise(int id, String name, String equipment, int targetSets, String targetReps, String notes) {
}
