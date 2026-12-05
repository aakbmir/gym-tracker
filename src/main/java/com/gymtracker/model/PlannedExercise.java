package com.gymtracker.model;

/**
 * One exercise picked for a day's workout.
 *
 * @param last     the most recent session before that day (null if never done)
 * @param onDay    what was logged on that day (null if nothing yet)
 */
public record PlannedExercise(BodyPart part, Exercise exercise, boolean completed,
                              WorkoutSession last, WorkoutSession onDay) {
}
