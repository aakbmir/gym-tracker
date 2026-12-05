package com.gymtracker.seed;

import com.gymtracker.model.BodyPart;
import com.gymtracker.model.Exercise;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The old leg-day checklist (warm-ups and stretches for "Legs A" on Tuesday and "Legs B" on Friday)
 * now lives as ordinary exercises: Legs A under Legs, Legs B under Glutes. Warm-ups go first in the
 * body part's list, stretches last; the equipment column says "Warm-up" or "Stretch".
 */
public final class LegRoutines {
    private LegRoutines() {}

    public static final String WARM_UP = "Warm-up";
    public static final String STRETCH = "Stretch";

    private static final Pattern SETS_X_REPS = Pattern.compile("^(\\d+)\\s*[×xX]\\s*(.+)$");
    private static final Pattern X_REPS = Pattern.compile("^[×xX]\\s*(.+)$");

    /** "Legs B" → Glutes; anything else (Legs A) → Legs. */
    public static BodyPart partFor(String routine) {
        return routine != null && routine.trim().equalsIgnoreCase("Legs B") ? BodyPart.GLUTES : BodyPart.LEGS;
    }

    public static boolean isWarmUp(String phase) {
        return phase != null && phase.toLowerCase().startsWith("warm");
    }

    /** One checklist item as an exercise; the dose ("2 × 60 s / side", "3 min") becomes sets × reps. */
    public static Exercise toExercise(String routine, String phase, String name, String dose, String notes) {
        String d = dose == null ? "" : dose.trim();
        int sets = 1;
        String reps = d;
        Matcher m = SETS_X_REPS.matcher(d);
        if (m.matches()) {
            sets = Integer.parseInt(m.group(1));
            reps = m.group(2).trim();
        } else if ((m = X_REPS.matcher(d)).matches()) {
            reps = m.group(1).trim();
        }
        boolean warm = isWarmUp(phase);
        String when = warm ? "Warm-up, before lifting" : "Stretch, after lifting";
        String day = partFor(routine) == BodyPart.GLUTES ? "Legs B (Fri)" : "Legs A (Tue)";
        String extra = notes == null || notes.isBlank() ? "" : ". " + notes.trim();
        if (reps.length() > 50) reps = reps.substring(0, 50);
        return new Exercise(0, name.trim(), warm ? WARM_UP : STRETCH, Math.max(1, sets), reps, when + ". " + day + extra);
    }
}
