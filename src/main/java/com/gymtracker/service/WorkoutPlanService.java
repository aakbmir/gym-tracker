package com.gymtracker.service;

import com.gymtracker.entity.WorkoutPlanEntity;
import com.gymtracker.model.*;
import com.gymtracker.repository.ExerciseRepository;
import com.gymtracker.repository.WorkoutPlanRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

/** The exercises picked for a day's workout and whether each one is done (table workout_plan). */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class WorkoutPlanService {

    private final WorkoutPlanRepository plans;
    private final ExerciseRepository exercises;
    private final WorkoutService workouts;

    public Set<Integer> plannedIds(LocalDate date) {
        Set<Integer> ids = new HashSet<>();
        plans.findForDate(date).forEach(p -> ids.add(p.getExercise().getId()));
        return ids;
    }

    public boolean isPlanned(LocalDate date, int exerciseId) {
        return plans.existsByPlanDateAndExerciseId(date, exerciseId);
    }

    /** The day's planned exercises grouped by body part (in body-part order), with last and same-day sessions. */
    public Map<BodyPart, List<PlannedExercise>> plan(LocalDate date) {
        Map<BodyPart, List<PlannedExercise>> out = new TreeMap<>();
        for (WorkoutPlanEntity p : plans.findForDate(date)) {
            var ex = p.getExercise();
            BodyPart part = ex.getBodyPart();
            List<WorkoutSession> history = workouts.history(part, ex.getId());
            WorkoutSession onDay = history.stream().filter(s -> s.date().equals(date)).findFirst().orElse(null);
            WorkoutSession last = history.stream().filter(s -> s.date().isBefore(date)).findFirst().orElse(null);
            out.computeIfAbsent(part, k -> new ArrayList<>())
                    .add(new PlannedExercise(part, ex.toRecord(), p.isCompleted(), last, onDay));
        }
        return out;
    }

    /** [completed, total] for the day. */
    public int[] progress(LocalDate date) {
        List<WorkoutPlanEntity> rows = plans.findForDate(date);
        return new int[]{(int) rows.stream().filter(WorkoutPlanEntity::isCompleted).count(), rows.size()};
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
        for (WorkoutPlanEntity p : plans.findForDate(date)) {
            if (parts.contains(p.getExercise().getBodyPart()) && !wanted.contains(p.getExercise().getId())) {
                plans.delete(p);
            }
        }
        Set<Integer> existing = plannedIds(date);
        int position = plans.maxPosition(date);
        for (int id : wanted) {
            if (existing.contains(id)) continue;
            plans.save(WorkoutPlanEntity.builder()
                    .planDate(date).exercise(exercises.getReferenceById(id)).position(++position).completed(false)
                    .build());
        }
    }

    /** Ticks or unticks an exercise; returns [completed, total]. */
    @Transactional
    public int[] setCompleted(LocalDate date, int exerciseId, boolean completed) {
        WorkoutPlanEntity p = plans.findByPlanDateAndExerciseId(date, exerciseId)
                .orElseThrow(() -> new NotFoundException("That exercise is not in the workout of " + date));
        p.setCompleted(completed);
        plans.flush();
        return progress(date);
    }

    /** Called after sets are logged: ticks the exercise if it is part of that day's workout. */
    @Transactional
    public boolean markCompletedIfPlanned(LocalDate date, int exerciseId) {
        return plans.findByPlanDateAndExerciseId(date, exerciseId).map(p -> {
            p.setCompleted(true);
            return true;
        }).orElse(false);
    }

    @Transactional
    public void remove(LocalDate date, int exerciseId) {
        plans.deleteEntry(date, exerciseId);
    }

    @Transactional
    public void clear(LocalDate date) {
        plans.deleteDay(date);
    }
}
