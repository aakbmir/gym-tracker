package com.gymtracker.model;

import java.time.LocalDate;
import java.util.List;

/**
 * Trend analysis of the weekly weigh-ins, following the lean-bulk rules: aim for
 * +0.15–0.35 kg/week, review every 2 weeks. The rate is the slope of a straight line fitted
 * through the weigh-ins of the last 4 weeks, which damps the noise of single readings.
 */
public record WeightReport(
        List<Point> points, // oldest first
        Double latestWeight,
        LocalDate latestDate,
        Double startWeight,
        Double ratePerWeek, // kg/week
        String rateBasis, // e.g. "trend of your last 4 weigh-ins"
        long daysTracked,
        LocalDate nextReview,
        boolean weighedThisWeek,
        Status status,
        String headline,
        String advice,
        Double kgToGoal,
        LocalDate projectedGoalDate,
        Double projectedAtMilestone // projected weight on the first milestone date
        ) {
    /** One weigh-in; {@code change} is kg versus the previous weigh-in (null for the first). */
    public record Point(LocalDate date, double weight, Double change, String notes) {}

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

        Status(String tone, String label) {
            this.tone = tone;
            this.label = label;
        }

        public String getTone() {
            return tone;
        }

        public String getLabel() {
            return label;
        }
    }

    public boolean hasData() {
        return !points.isEmpty();
    }
}
