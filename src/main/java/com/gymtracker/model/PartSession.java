package com.gymtracker.model;

import java.time.LocalDate;
import java.util.List;

/** One day a body part was trained: every exercise of that part done that day, in library order. */
public record PartSession(LocalDate date, List<WorkoutSession> exercises) {}
