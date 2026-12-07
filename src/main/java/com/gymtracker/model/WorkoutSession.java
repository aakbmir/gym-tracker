package com.gymtracker.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** All sets of one exercise performed on one calendar day. */
public record WorkoutSession(LocalDate date, List<SetEntry> sets) {

    public double totalVolume() {
        return sets.stream().mapToDouble(set -> set.reps() * set.weight()).sum();
    }

    public double topWeight() {
        return sets.stream().mapToDouble(SetEntry::weight).max().orElse(0);
    }

    /** Reps performed with the heaviest weight of the session. */
    public int repsAtTopWeight() {
        double top = topWeight();
        return sets.stream()
                .filter(set -> set.weight() == top)
                .mapToInt(SetEntry::reps)
                .max()
                .orElse(0);
    }

    public int totalReps() {
        return sets.stream().mapToInt(SetEntry::reps).sum();
    }

    public String notes() {
        return sets.stream()
                .map(SetEntry::notes)
                .filter(note -> note != null && !note.isBlank())
                .findFirst()
                .orElse("");
    }

    public String exerciseName() {
        return sets.isEmpty() ? "" : sets.get(0).exerciseName();
    }

    /** The sets in one short line, weights grouped: "60 kg: 10, 10 · 65 kg: 8"; no weight is "BW: 12, 10". */
    public String setsText() {
        List<String> groups = new ArrayList<>();
        Double groupWeight = null;
        StringBuilder group = null;
        for (SetEntry set : sets) {
            if (group == null || set.weight() != groupWeight) {
                if (group != null) groups.add(group.toString());
                groupWeight = set.weight();
                group = new StringBuilder(set.weight() == 0 ? "BW" : weightText(set.weight()) + " kg")
                        .append(": ")
                        .append(set.reps());
            } else {
                group.append(", ").append(set.reps());
            }
        }
        if (group != null) groups.add(group.toString());
        return String.join(" · ", groups);
    }

    private static String weightText(double weight) {
        if (weight == Math.rint(weight)) return String.valueOf((long) weight);
        return String.format(Locale.ROOT, "%.2f", weight).replaceAll("0+$", "").replaceAll("\\.$", "");
    }
}
