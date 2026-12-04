package com.gymtracker.model;

import java.time.LocalDate;

/** Targets from the lean-bulk context file (71 kg start, 177 cm). */
public final class WeightGoals {
    private WeightGoals() {}

    public static final double START_WEIGHT = 71.0;
    public static final double GOAL_LOW = 77.0;
    public static final double GOAL_HIGH = 78.0;
    public static final double RATE_LOW = 0.15;   // kg/week
    public static final double RATE_HIGH = 0.35;  // kg/week
    public static final double RATE_CUT = 0.5;    // above this after week 2: remove ~150 kcal
    public static final double MEDICAL_KCAL = 2850; // "~2,900 kcal with no gain over 4 weeks"
    public static final double NO_GAIN_RATE = 0.05; // under 0.2 kg over 4 weeks counts as "no gain" (scale noise)

    public static final LocalDate MILESTONE_DATE = LocalDate.of(2027, 3, 1);
    public static final double MILESTONE_LOW = 74.0;
    public static final double MILESTONE_HIGH = 75.0;
    public static final LocalDate GOAL_DATE_EARLY = LocalDate.of(2027, 5, 1);
    public static final LocalDate GOAL_DATE_LATE = LocalDate.of(2027, 6, 30);
}
