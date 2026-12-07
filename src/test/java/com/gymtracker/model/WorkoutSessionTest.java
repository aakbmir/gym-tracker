package com.gymtracker.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class WorkoutSessionTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 1);

    private static SetEntry set(int number, int reps, double weight) {
        return new SetEntry(DAY, 1, "Bench press", number, reps, weight, "");
    }

    @Test
    void setsTextGroupsSetsOfTheSameWeight() {
        WorkoutSession session = new WorkoutSession(DAY, List.of(set(1, 10, 60), set(2, 10, 60), set(3, 8, 62.5)));
        assertEquals("60 kg: 10, 10 · 62.5 kg: 8", session.setsText());
        assertEquals("Bench press", session.exerciseName());
    }

    @Test
    void setsTextShowsBodyweightSets() {
        assertEquals("BW: 12, 10", new WorkoutSession(DAY, List.of(set(1, 12, 0), set(2, 10, 0))).setsText());
    }
}
