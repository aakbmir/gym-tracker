package com.gymtracker.service;

import com.gymtracker.model.*;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/** Exercise library CRUD and workout logging (tables exercise, set_entry). */
@Service
@Transactional(readOnly = true)
public class WorkoutService {

    private static final String SET_SELECT = """
            select e.body_part, s.workout_date, s.exercise_id, e.name, s.set_number, s.reps, s.weight, s.notes
            from set_entry s join exercise e on e.id = s.exercise_id
            """;
    private static final RowMapper<SetEntry> SET_MAPPER = (rs, i) -> new SetEntry(
            rs.getObject("workout_date", LocalDate.class), rs.getInt("exercise_id"), rs.getString("name"),
            rs.getInt("set_number"), rs.getInt("reps"), rs.getDouble("weight"), rs.getString("notes"));

    private final JdbcClient db;

    public WorkoutService(JdbcClient db) {
        this.db = db;
    }

    // ---------- exercise library ----------

    public List<Exercise> exercises(BodyPart part) {
        return db.sql("""
                        select id, name, equipment, target_sets, target_reps, notes
                        from exercise where body_part = ? order by position, id""")
                .param(part.name()).query(Exercise.class).list();
    }

    public Exercise exercise(BodyPart part, int id) {
        return db.sql("""
                        select id, name, equipment, target_sets, target_reps, notes
                        from exercise where id = ? and body_part = ?""")
                .params(id, part.name()).query(Exercise.class).optional()
                .orElseThrow(() -> new NotFoundException("No " + part.getDisplayName() + " exercise with id " + id));
    }

    @Transactional
    public Exercise addExercise(BodyPart part, ExerciseForm form) {
        Exercise ex = toExercise(0, form);
        int position = db.sql("select coalesce(max(position), 0) + 1 from exercise where body_part = ?")
                .param(part.name()).query(Integer.class).single();
        return new Exercise(insertExercise(part, ex, position), ex.name(), ex.equipment(), ex.targetSets(),
                ex.targetReps(), ex.notes());
    }

    /** Inserts an exercise and returns its new id (also used by the data importer). */
    @Transactional
    public int insertExercise(BodyPart part, Exercise ex, int position) {
        var keys = new GeneratedKeyHolder();
        db.sql("""
                        insert into exercise (body_part, name, equipment, target_sets, target_reps, notes, position)
                        values (?, ?, ?, ?, ?, ?, ?)""")
                .params(part.name(), ex.name(), nz(ex.equipment()), ex.targetSets(), nz(ex.targetReps()),
                        nz(ex.notes()), position)
                .update(keys, "id");
        return Objects.requireNonNull(keys.getKey()).intValue();
    }

    @Transactional
    public void updateExercise(BodyPart part, int id, ExerciseForm form) {
        Exercise ex = toExercise(id, form);
        int n = db.sql("""
                        update exercise set name = ?, equipment = ?, target_sets = ?, target_reps = ?, notes = ?
                        where id = ? and body_part = ?""")
                .params(ex.name(), ex.equipment(), ex.targetSets(), ex.targetReps(), ex.notes(), id, part.name())
                .update();
        if (n == 0) throw new NotFoundException("No exercise with id " + id);
    }

    /** Deletes the exercise and (by cascade) its logged sets. */
    @Transactional
    public void deleteExercise(BodyPart part, int id) {
        db.sql("delete from exercise where id = ? and body_part = ?").params(id, part.name()).update();
    }

    private static Exercise toExercise(int id, ExerciseForm f) {
        if (f.name() == null || f.name().isBlank()) throw new IllegalArgumentException("Exercise name is required");
        return new Exercise(id, f.name().trim(), nz(f.equipment()).trim(),
                f.targetSets() == null ? 3 : Math.max(1, f.targetSets()), nz(f.targetReps()).trim(),
                nz(f.notes()).trim());
    }

    // ---------- workout log ----------

    /** Sessions of one exercise, newest first. */
    public List<WorkoutSession> history(BodyPart part, int exerciseId) {
        return sessions(db.sql(SET_SELECT + " where s.exercise_id = ? and e.body_part = ?")
                .params(exerciseId, part.name()).query(SET_MAPPER).list());
    }

    /** Most recent session per exercise id of a body part. */
    public Map<Integer, WorkoutSession> lastSessions(BodyPart part) {
        Map<Integer, List<SetEntry>> byExercise = db.sql(SET_SELECT + " where e.body_part = ?")
                .param(part.name()).query(SET_MAPPER).list().stream()
                .collect(Collectors.groupingBy(SetEntry::exerciseId));
        Map<Integer, WorkoutSession> out = new HashMap<>();
        byExercise.forEach((id, sets) -> out.put(id, sessions(sets).get(0)));
        return out;
    }

    /** Replaces whatever was logged for this exercise on that date. */
    @Transactional
    public void logSession(BodyPart part, int exerciseId, LocalDate date, List<SetInput> sets, String notes) {
        exercise(part, exerciseId); // 404 if it is not this body part's exercise
        db.sql("delete from set_entry where exercise_id = ? and workout_date = ?").params(exerciseId, date).update();
        int n = 1;
        for (SetInput in : sets) {
            if (in.reps() == null && in.weight() == null) continue;
            insertSet(exerciseId, date, n, in.reps() == null ? 0 : in.reps(), in.weight() == null ? 0 : in.weight(),
                    n == 1 ? nz(notes).trim() : "");
            n++;
        }
    }

    @Transactional
    public void insertSet(int exerciseId, LocalDate date, int setNumber, int reps, double weight, String notes) {
        db.sql("""
                        insert into set_entry (exercise_id, workout_date, set_number, reps, weight, notes)
                        values (?, ?, ?, ?, ?, ?)""")
                .params(exerciseId, date, setNumber, reps, weight, nz(notes)).update();
    }

    @Transactional
    public void deleteSession(BodyPart part, int exerciseId, LocalDate date) {
        db.sql("""
                        delete from set_entry where exercise_id = ? and workout_date = ?
                        and exercise_id in (select id from exercise where body_part = ?)""")
                .params(exerciseId, date, part.name()).update();
    }

    // ---------- calendar / dashboard ----------

    /** Everything logged on a day: body part -> exercise name -> session. */
    public Map<BodyPart, Map<String, WorkoutSession>> day(LocalDate date) {
        record Row(BodyPart part, SetEntry set) {}
        List<Row> rows = db.sql(SET_SELECT + " where s.workout_date = ? order by e.position, e.id, s.set_number")
                .param(date)
                .query((rs, i) -> new Row(BodyPart.valueOf(rs.getString("body_part")), SET_MAPPER.mapRow(rs, i)))
                .list();
        Map<BodyPart, Map<String, WorkoutSession>> out = new LinkedHashMap<>();
        for (BodyPart part : BodyPart.values()) {
            Map<String, List<SetEntry>> byName = rows.stream().filter(r -> r.part() == part).map(Row::set)
                    .collect(Collectors.groupingBy(SetEntry::exerciseName, LinkedHashMap::new, Collectors.toList()));
            if (byName.isEmpty()) continue;
            Map<String, WorkoutSession> exercises = new LinkedHashMap<>();
            byName.forEach((name, sets) -> exercises.put(name, new WorkoutSession(date, sets)));
            out.put(part, exercises);
        }
        return out;
    }

    /** Which body parts were trained on each day of the range (inclusive). */
    public Map<LocalDate, Set<BodyPart>> trainedDays(LocalDate from, LocalDate to) {
        Map<LocalDate, Set<BodyPart>> out = new TreeMap<>();
        db.sql("""
                        select distinct s.workout_date, e.body_part
                        from set_entry s join exercise e on e.id = s.exercise_id
                        where s.workout_date between ? and ?""")
                .params(from, to)
                .query(rs -> {
                    out.computeIfAbsent(rs.getObject("workout_date", LocalDate.class),
                            d -> EnumSet.noneOf(BodyPart.class)).add(BodyPart.valueOf(rs.getString("body_part")));
                });
        return out;
    }

    /** Number of sets logged in the range (inclusive). */
    public int setCount(LocalDate from, LocalDate to) {
        return db.sql("select count(*) from set_entry where workout_date between ? and ?")
                .params(from, to).query(Integer.class).single();
    }

    /** The last date each body part was trained. */
    public Map<BodyPart, LocalDate> lastTrainedByPart() {
        Map<BodyPart, LocalDate> out = new EnumMap<>(BodyPart.class);
        db.sql("""
                        select e.body_part, max(s.workout_date) as last_date
                        from set_entry s join exercise e on e.id = s.exercise_id group by e.body_part""")
                .query(rs -> {
                    LocalDate d = rs.getObject("last_date", LocalDate.class);
                    out.put(BodyPart.valueOf(rs.getString("body_part")), d);
                });
        return out;
    }

    public int exerciseCount() {
        return db.sql("select count(*) from exercise").query(Integer.class).single();
    }

    private static List<WorkoutSession> sessions(List<SetEntry> sets) {
        return sets.stream()
                .collect(Collectors.groupingBy(SetEntry::date))
                .entrySet().stream()
                .map(e -> new WorkoutSession(e.getKey(), e.getValue().stream()
                        .sorted(Comparator.comparingInt(SetEntry::setNumber)).toList()))
                .sorted(Comparator.comparing(WorkoutSession::date).reversed())
                .toList();
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
