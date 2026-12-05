package com.gymtracker.model;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

/** The 5-day lean-bulk week (Dubai weekend Sat–Sun off). */
public final class WeeklySchedule {
    private WeeklySchedule() {}

    public record Day(DayOfWeek dayOfWeek, String session, String duration, String pick, List<BodyPart> parts) {
        public String shortName() {
            String dayName = dayOfWeek.name();
            return dayName.charAt(0) + dayName.substring(1, 3).toLowerCase();
        }

        public boolean isRest() {
            return parts.isEmpty();
        }
    }

    private static final List<Day> WEEK = List.of(
            new Day(
                    DayOfWeek.MONDAY,
                    "Chest + Triceps",
                    "~55 min",
                    "Chest 5: 2 upper presses, 1 middle press, 1 upper fly, 1 middle fly. "
                            + "Triceps 3: 1 overhead first, 1 lying/compound, 1 pushdown.",
                    List.of(BodyPart.CHEST, BodyPart.TRICEPS)),
            new Day(
                    DayOfWeek.TUESDAY,
                    "Legs A: quads, glutes, adductors + flexibility",
                    "~60 min",
                    "All warm-up moves, 5 strength, 1 core, all flexibility stretches.",
                    List.of(BodyPart.LEGS, BodyPart.ABS)),
            new Day(
                    DayOfWeek.WEDNESDAY,
                    "Back + Biceps",
                    "~55 min",
                    "Back 5: 2 vertical pulls, 1 row elbows in/mid, 1 row elbows out, 1 hip hinge. "
                            + "Biceps 3: 1 stretch curl first, 1 preacher/standing, 1 hammer.",
                    List.of(BodyPart.BACK, BodyPart.BICEPS)),
            new Day(
                    DayOfWeek.THURSDAY,
                    "Shoulders",
                    "~50 min",
                    "5–6: 1 press first, 2 side raises, 1 rear delt, face pull or 1 shrug.",
                    List.of(BodyPart.SHOULDERS)),
            new Day(
                    DayOfWeek.FRIDAY,
                    "Legs B: hamstrings, glutes, calves, core + flexibility",
                    "~60 min",
                    "All warm-up moves, 5 strength (hip thrust always), 1–2 core, all flexibility.",
                    List.of(BodyPart.LEGS, BodyPart.GLUTES, BodyPart.ABS)),
            new Day(DayOfWeek.SATURDAY, "Rest", "", "Optional easy swim; 10-min hip routine.", List.of()),
            new Day(DayOfWeek.SUNDAY, "Rest", "", "Optional easy swim; 10-min hip routine.", List.of()));

    public static List<Day> week() {
        return WEEK;
    }

    public static Day of(LocalDate date) {
        return WEEK.get(date.getDayOfWeek().getValue() - 1);
    }
}
