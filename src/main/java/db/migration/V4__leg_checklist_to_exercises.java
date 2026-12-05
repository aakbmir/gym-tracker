package db.migration;

import com.gymtracker.model.BodyPart;
import com.gymtracker.model.Exercise;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Moves the leg-day checklist into the exercise library (Legs A → Legs, Legs B → Glutes; warm-ups
 * first, stretches last) and drops the checklist tables. Their daily ticks are not carried over.
 * On a new database the tables are still empty here, so nothing is copied; V5 adds the starter items.
 * Self-contained on purpose: an applied migration must keep doing exactly the same thing.
 */
public class V4__leg_checklist_to_exercises extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        Connection c = context.getConnection();
        for (BodyPart part : List.of(BodyPart.LEGS, BodyPart.GLUTES)) {
            List<Exercise> warm = new ArrayList<>(), stretch = new ArrayList<>();
            try (Statement st = c.createStatement();
                 ResultSet rs = st.executeQuery("select routine, phase, name, dose, notes from mobility_item order by position, id")) {
                while (rs.next()) {
                    String routine = rs.getString(1), phase = rs.getString(2);
                    if (partFor(routine) != part) continue;
                    Exercise e = toExercise(routine, phase, rs.getString(3), rs.getString(4), rs.getString(5));
                    (isWarmUp(phase) ? warm : stretch).add(e);
                }
            }
            if (warm.isEmpty() && stretch.isEmpty()) continue;
            try (PreparedStatement ps = c.prepareStatement("update exercise set position = position + ? where body_part = ?")) {
                ps.setInt(1, warm.size());
                ps.setString(2, part.name());
                ps.executeUpdate();
            }
            int max = 0;
            try (PreparedStatement ps = c.prepareStatement("select coalesce(max(position), 0) from exercise where body_part = ?")) {
                ps.setString(1, part.name());
                try (ResultSet rs = ps.executeQuery()) { if (rs.next()) max = rs.getInt(1); }
            }
            int pos = 1;
            for (Exercise e : warm) insert(c, part, e, pos++);
            pos = Math.max(max, warm.size()) + 1;
            for (Exercise e : stretch) insert(c, part, e, pos++);
        }
        try (Statement st = c.createStatement()) {
            st.execute("drop table mobility_log");
            st.execute("drop table mobility_item");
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
        return new Exercise(0, name.trim(), warm ? "Warm-up" : "Stretch", Math.max(1, sets), reps, when + ". " + day + extra);
    }

    private static void insert(Connection c, BodyPart part, Exercise e, int position) throws Exception {
        try (PreparedStatement ps = c.prepareStatement("""
                insert into exercise (body_part, name, equipment, target_sets, target_reps, notes, position)
                values (?, ?, ?, ?, ?, ?, ?)""")) {
            ps.setString(1, part.name());
            ps.setString(2, e.name());
            ps.setString(3, e.equipment());
            ps.setInt(4, e.targetSets());
            ps.setString(5, e.targetReps());
            ps.setString(6, e.notes().length() > 500 ? e.notes().substring(0, 500) : e.notes());
            ps.setInt(7, position);
            ps.executeUpdate();
        }
    }
}
