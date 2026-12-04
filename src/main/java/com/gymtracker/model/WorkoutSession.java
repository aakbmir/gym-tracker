package com.gymtracker.model;

import java.time.LocalDate;
import java.util.List;

/** All sets of one exercise performed on one calendar day. */
public record WorkoutSession(LocalDate date, List<SetEntry> sets) {

    public double totalVolume() {
        return sets.stream().mapToDouble(s -> s.reps() * s.weight()).sum();
    }

    public double topWeight() {
        return sets.stream().mapToDouble(SetEntry::weight).max().orElse(0);
    }

    /** Reps performed with the heaviest weight of the session. */
    public int repsAtTopWeight() {
        double top = topWeight();
        return sets.stream().filter(s -> s.weight() == top).mapToInt(SetEntry::reps).max().orElse(0);
    }

    public int totalReps() {
        return sets.stream().mapToInt(SetEntry::reps).sum();
    }

    public String notes() {
        return sets.stream().map(SetEntry::notes)
                .filter(n -> n != null && !n.isBlank())
                .findFirst().orElse("");
    }
}
