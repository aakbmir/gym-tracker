package db.migration;

import com.gymtracker.model.BodyPart;
import com.gymtracker.model.Exercise;
import com.gymtracker.seed.LegRoutines;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Moves the leg-day checklist into the exercise library (Legs A → Legs, Legs B → Glutes; warm-ups
 * first, stretches last) and drops the checklist tables. Their daily ticks are not carried over.
 * On a new database the tables are still empty here, so nothing is copied; the seed adds the items.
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
                    if (LegRoutines.partFor(routine) != part) continue;
                    Exercise e = LegRoutines.toExercise(routine, phase, rs.getString(3), rs.getString(4), rs.getString(5));
                    (LegRoutines.isWarmUp(phase) ? warm : stretch).add(e);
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
