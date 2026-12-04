package com.gymtracker.model;

import java.time.LocalDate;
import java.util.List;

/**
 * Trend analysis of the weigh-ins, following the lean-bulk rules: judge by the 7-day average,
 * aim for +0.15–0.35 kg/week, review every 2 weeks.
 */
public record WeightReport(
        List<Point> points,          // oldest first, for the chart and table
        Double currentAverage,       // 7-day average ending at the latest weigh-in
        Double startAverage,         // 7-day average of the first week
        Double ratePerWeek,          // kg/week, over the last 2 weeks (or the span so far)
        String rateBasis,            // e.g. "last 2 weeks"
        long daysTracked,
        LocalDate nextReview,
        Status status,
        String headline,
        String advice,
        Double kgToGoal,
        LocalDate projectedGoalDate,
        Double projectedAtMilestone  // projected 7-day average on the first milestone date
) {
    public record Point(LocalDate date, double weight, double average, String notes) {}

    public enum Status {
        NO_DATA("neutral", "No data"),
        COLLECTING("neutral", "Collecting"),
        ON_TARGET("good", "On target"),
        BELOW("warning", "Below target"),
        SLIGHTLY_FAST("warning", "Slightly fast"),
        TOO_FAST("serious", "Too fast"),
        MEDICAL("critical", "Check with GP");

        private final String tone;
        private final String label;

        Status(String tone, String label) { this.tone = tone; this.label = label; }
        public String getTone() { return tone; }
        public String getLabel() { return label; }
    }

    public boolean hasData() { return !points.isEmpty(); }
}
