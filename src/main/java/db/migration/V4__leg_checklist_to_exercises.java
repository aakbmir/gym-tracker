package db.migration;

import com.gymtracker.model.BodyPart;
import com.gymtracker.model.Exercise;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * Moves the leg-day checklist into the exercise library (Legs A → Legs, Legs B → Glutes; warm-ups
 * first, stretches last) and drops the checklist tables. Their daily ticks are not carried over.
 * On a new database the tables are still empty here, so nothing is copied; V5 adds the starter items.
 * Self-contained on purpose: an applied migration must keep doing exactly the same thing.
 */
public class V4__leg_checklist_to_exercises extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        for (BodyPart part : List.of(BodyPart.LEGS, BodyPart.GLUTES)) {
            List<Exercise> warm = new ArrayList<>(), stretch = new ArrayList<>();
            try (Statement statement = connection.createStatement();
                    ResultSet resultSet = statement.executeQuery(
                            "select routine, phase, name, dose, notes from mobility_item order by position, id")) {
                while (resultSet.next()) {
                    String routine = resultSet.getString(1), phase = resultSet.getString(2);
                    if (partFor(routine) != part) continue;
                    Exercise exercise = toExercise(
                            routine, phase, resultSet.getString(3), resultSet.getString(4), resultSet.getString(5));
                    (isWarmUp(phase) ? warm : stretch).add(exercise);
                }
            }
            if (warm.isEmpty() && stretch.isEmpty()) continue;
            try (PreparedStatement statement =
                    connection.prepareStatement("update exercise set position = position + ? where body_part = ?")) {
                statement.setInt(1, warm.size());
                statement.setString(2, part.name());
                statement.executeUpdate();
            }
            int max = 0;
            try (PreparedStatement statement = connection.prepareStatement(
                    "select coalesce(max(position), 0) from exercise where body_part = ?")) {
                statement.setString(1, part.name());
                try (ResultSet resultSet = statement.executeQuery()) {
                    if (resultSet.next()) max = resultSet.getInt(1);
                }
            }
            int pos = 1;
            for (Exercise exercise : warm) insert(connection, part, exercise, pos++);
            pos = Math.max(max, warm.size()) + 1;
            for (Exercise exercise : stretch) insert(connection, part, exercise, pos++);
        }
        try (Statement statement = connection.createStatement()) {
            statement.execute("drop table mobility_log");
            statement.execute("drop table mobility_item");
        }
    }

    private static final Pattern SETS_X_REPS = Pattern.compile("^(\\d+)\\s*[×xX]\\s*(.+)$");
    private static final Pattern X_REPS = Pattern.compile("^[×xX]\\s*(.+)$");

    /** "Legs B" → Glutes; anything else (Legs A) → Legs. */
    static BodyPart partFor(String routine) {
        return routine != null && routine.trim().equalsIgnoreCase("Legs B") ? BodyPart.GLUTES : BodyPart.LEGS;
    }

    static boolean isWarmUp(String phase) {
        return phase != null && phase.toLowerCase().startsWith("warm");
    }

    /** One checklist item as an exercise; the dose ("2 × 60 s / side", "3 min") becomes sets × reps. */
    static Exercise toExercise(String routine, String phase, String name, String dose, String notes) {
        String trimmedDose = dose == null ? "" : dose.trim();
        int sets = 1;
        String reps = trimmedDose;
        Matcher matcher = SETS_X_REPS.matcher(trimmedDose);
        if (matcher.matches()) {
            sets = Integer.parseInt(matcher.group(1));
            reps = matcher.group(2).trim();
        } else if ((matcher = X_REPS.matcher(trimmedDose)).matches()) {
            reps = matcher.group(1).trim();
        }
        boolean warm = isWarmUp(phase);
        String when = warm ? "Warm-up, before lifting" : "Stretch, after lifting";
        String day = partFor(routine) == BodyPart.GLUTES ? "Legs B (Fri)" : "Legs A (Tue)";
        String extra = notes == null || notes.isBlank() ? "" : ". " + notes.trim();
        if (reps.length() > 50) reps = reps.substring(0, 50);
        return new Exercise(
                0, name.trim(), warm ? "Warm-up" : "Stretch", Math.max(1, sets), reps, when + ". " + day + extra);
    }

    private static void insert(Connection connection, BodyPart part, Exercise exercise, int position) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement(
                """
                insert into exercise (body_part, name, equipment, target_sets, target_reps, notes, position)
                values (?, ?, ?, ?, ?, ?, ?)""")) {
            statement.setString(1, part.name());
            statement.setString(2, exercise.name());
            statement.setString(3, exercise.equipment());
            statement.setInt(4, exercise.targetSets());
            statement.setString(5, exercise.targetReps());
            statement.setString(
                    6, exercise.notes().length() > 500 ? exercise.notes().substring(0, 500) : exercise.notes());
            statement.setInt(7, position);
            statement.executeUpdate();
        }
    }
}
