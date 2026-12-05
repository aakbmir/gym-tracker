package com.gymtracker.service;

import com.gymtracker.model.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

/** The exercises picked for a day's workout and whether each one is done (table workout_plan). */
@Service
@Transactional(readOnly = true)
public class WorkoutPlanService {

    private final JdbcClient db;
    private final WorkoutService workouts;

    public WorkoutPlanService(JdbcClient db, WorkoutService workouts) {
        this.db = db;
        this.workouts = workouts;
    }

    private record Row(int exerciseId, String bodyPart, boolean completed) {}

    private List<Row> rows(LocalDate date) {
        return db.sql("""
                        select p.exercise_id, e.body_part, p.completed
                        from workout_plan p join exercise e on e.id = p.exercise_id
                        where p.plan_date = ? order by p.position, p.id""")
                .param(date).query(Row.class).list();
    }

    public Set<Integer> plannedIds(LocalDate date) {
        Set<Integer> ids = new HashSet<>();
        rows(date).forEach(r -> ids.add(r.exerciseId()));
        return ids;
    }

    public boolean isPlanned(LocalDate date, int exerciseId) {
        return db.sql("select count(*) from workout_plan where plan_date = ? and exercise_id = ?")
                .params(date, exerciseId).query(Integer.class).single() > 0;
    }

    /** The day's planned exercises grouped by body part (in body-part order), with last and same-day sessions. */
    public Map<BodyPart, List<PlannedExercise>> plan(LocalDate date) {
        List<Row> rows = rows(date);
        Map<BodyPart, List<PlannedExercise>> out = new TreeMap<>();
        for (Row r : rows) {
            BodyPart part = BodyPart.valueOf(r.bodyPart());
            Exercise ex = workouts.exercise(part, r.exerciseId());
            List<WorkoutSession> history = workouts.history(part, r.exerciseId());
            WorkoutSession onDay = history.stream().filter(s -> s.date().equals(date)).findFirst().orElse(null);
            WorkoutSession last = history.stream().filter(s -> s.date().isBefore(date)).findFirst().orElse(null);
            out.computeIfAbsent(part, k -> new ArrayList<>()).add(new PlannedExercise(part, ex, r.completed(), last, onDay));
        }
        return out;
    }

    /** [completed, total] for the day. */
    public int[] progress(LocalDate date) {
        List<Row> rows = rows(date);
        return new int[]{(int) rows.stream().filter(Row::completed).count(), rows.size()};
    }

    /**
     * Sets the day's selection for the given body parts: keeps ticks on exercises still selected, adds new ones,
     * drops unselected ones. Exercises of other body parts already in the plan are left alone.
     */
    @Transactional
    public void choose(LocalDate date, Collection<BodyPart> parts, Collection<Integer> exerciseIds) {
        Set<Integer> wanted = new LinkedHashSet<>();
        for (BodyPart part : parts) {
            for (Exercise ex : workouts.exercises(part)) {
                if (exerciseIds.contains(ex.id())) wanted.add(ex.id());
            }
        }
        for (Row r : rows(date)) {
            if (parts.contains(BodyPart.valueOf(r.bodyPart())) && !wanted.contains(r.exerciseId())) {
                remove(date, r.exerciseId());
            }
        }
        Set<Integer> existing = plannedIds(date);
        int position = db.sql("select coalesce(max(position), 0) from workout_plan where plan_date = ?")
                .param(date).query(Integer.class).single();
        for (int id : wanted) {
            if (existing.contains(id)) continue;
            db.sql("insert into workout_plan (plan_date, exercise_id, position, completed) values (?, ?, ?, ?)")
                    .params(date, id, ++position, false).update();
        }
    }

    /** Ticks or unticks an exercise; returns [completed, total]. */
    @Transactional
    public int[] setCompleted(LocalDate date, int exerciseId, boolean completed) {
        int n = db.sql("update workout_plan set completed = ? where plan_date = ? and exercise_id = ?")
                .params(completed, date, exerciseId).update();
        if (n == 0) throw new NotFoundException("That exercise is not in the workout of " + date);
        return progress(date);
    }

    /** Called after sets are logged: ticks the exercise if it is part of that day's workout. */
    @Transactional
    public boolean markCompletedIfPlanned(LocalDate date, int exerciseId) {
        return db.sql("update workout_plan set completed = true where plan_date = ? and exercise_id = ?")
                .params(date, exerciseId).update() > 0;
    }

    @Transactional
    public void remove(LocalDate date, int exerciseId) {
        db.sql("delete from workout_plan where plan_date = ? and exercise_id = ?").params(date, exerciseId).update();
    }

    @Transactional
    public void clear(LocalDate date) {
        db.sql("delete from workout_plan where plan_date = ?").param(date).update();
    }
}
