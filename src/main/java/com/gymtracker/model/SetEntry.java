package com.gymtracker.model;

import java.time.LocalDate;

/** One performed set ("Workout Log" sheet row). */
public record SetEntry(LocalDate date, int exerciseId, String exerciseName, int setNumber,
                       int reps, double weight, String notes) {
}
