package com.gymtracker.service;

import com.gymtracker.entity.ExerciseEntity;
import com.gymtracker.entity.SetEntryEntity;
import com.gymtracker.entity.WorkoutPlanEntity;
import com.gymtracker.model.*;
import com.gymtracker.repository.ExerciseRepository;
import com.gymtracker.repository.SetEntryRepository;
import com.gymtracker.repository.WorkoutPlanRepository;
import com.gymtracker.shared.NotFoundException;
import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** A day's workout: the exercises picked or logged for it and whether each one is done (table workout_plan). */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class WorkoutPlanService {

    private final WorkoutPlanRepository plans;
    private final ExerciseRepository exercises;
    private final WorkoutService workouts;
    private final SetEntryRepository sets;

    /**
     * The day's workout: the exercises picked for it (in their order) plus every exercise with sets logged that day,
     * so a workout logged straight from Track Workout shows up too. Logged-only exercises count as done.
     */
    private Map<Integer, DayExercise> dayExercises(LocalDate date) {
        Map<Integer, DayExercise> byExerciseId = new LinkedHashMap<>();
        for (WorkoutPlanEntity planEntry : plans.findForDate(date)) {
            byExerciseId.put(
                    planEntry.getExercise().getId(), new DayExercise(planEntry.getExercise(), planEntry.isCompleted()));
        }
        for (SetEntryEntity setEntry : sets.findForDate(date)) {
            byExerciseId.putIfAbsent(setEntry.getExercise().getId(), new DayExercise(setEntry.getExercise(), true));
        }
        return byExerciseId;
    }

    private record DayExercise(ExerciseEntity exercise, boolean completed) {}

    public Set<Integer> plannedIds(LocalDate date) {
        return new HashSet<>(dayExercises(date).keySet());
    }

    public boolean isPlanned(LocalDate date, int exerciseId) {
        return dayExercises(date).containsKey(exerciseId);
    }

    /** The day's exercises grouped by body part (in body-part order), with last and same-day sessions. */
    public Map<BodyPart, List<PlannedExercise>> plan(LocalDate date) {
        Map<BodyPart, List<PlannedExercise>> out = new TreeMap<>();
        for (DayExercise dayExercise : dayExercises(date).values()) {
            ExerciseEntity exercise = dayExercise.exercise();
            BodyPart part = exercise.getBodyPart();
            List<WorkoutSession> history = workouts.history(part, exercise.getId());
            WorkoutSession onDay = history.stream()
                    .filter(session -> session.date().equals(date))
                    .findFirst()
                    .orElse(null);
            WorkoutSession last = history.stream()
                    .filter(session -> session.date().isBefore(date))
                    .findFirst()
                    .orElse(null);
            out.computeIfAbsent(part, newPart -> new ArrayList<>())
                    .add(new PlannedExercise(part, exercise.toRecord(), dayExercise.completed(), last, onDay));
        }
        return out;
    }

    /** [completed, total] for the day. */
    public int[] progress(LocalDate date) {
        Collection<DayExercise> dayExercises = dayExercises(date).values();
        int completed =
                (int) dayExercises.stream().filter(DayExercise::completed).count();
        return new int[] {completed, dayExercises.size()};
    }

    /**
     * Sets the day's selection for the given body parts: keeps ticks on exercises still selected, adds new ones,
     * drops unselected ones. Exercises of other body parts already in the plan are left alone.
     */
    @Transactional
    public void choose(LocalDate date, Collection<BodyPart> parts, Collection<Integer> exerciseIds) {
        Set<Integer> wanted = new LinkedHashSet<>();
        for (BodyPart part : parts) {
            for (Exercise exercise : workouts.exercises(part)) {
                if (exerciseIds.contains(exercise.id())) wanted.add(exercise.id());
            }
        }
        for (WorkoutPlanEntity planEntry : plans.findForDate(date)) {
            if (parts.contains(planEntry.getExercise().getBodyPart())
                    && !wanted.contains(planEntry.getExercise().getId())) {
                plans.delete(planEntry);
            }
        }
        Set<Integer> existing = plannedIds(date);
        int position = plans.maxPosition(date);
        for (int id : wanted) {
            if (existing.contains(id)) continue;
            plans.save(WorkoutPlanEntity.builder()
                    .planDate(date)
                    .exercise(exercises.getReferenceById(id))
                    .position(++position)
                    .completed(false)
                    .build());
        }
    }

    /** Ticks or unticks an exercise (adding it to the day's workout if needed); returns [completed, total]. */
    @Transactional
    public int[] setCompleted(LocalDate date, int exerciseId, boolean completed) {
        entryFor(date, exerciseId).setCompleted(completed);
        plans.flush();
        return progress(date);
    }

    /** Called after sets are logged: the exercise becomes part of that day's workout, ticked as done. */
    @Transactional
    public void markCompleted(LocalDate date, int exerciseId) {
        entryFor(date, exerciseId).setCompleted(true);
    }

    private WorkoutPlanEntity entryFor(LocalDate date, int exerciseId) {
        return plans.findByPlanDateAndExerciseId(date, exerciseId)
                .orElseGet(() -> plans.save(WorkoutPlanEntity.builder()
                        .planDate(date)
                        .exercise(exercises
                                .findById(exerciseId)
                                .orElseThrow(() -> new NotFoundException("No exercise " + exerciseId)))
                        .position(plans.maxPosition(date) + 1)
                        .completed(false)
                        .build()));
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
