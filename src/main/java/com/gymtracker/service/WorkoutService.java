package com.gymtracker.service;

import com.gymtracker.entity.ExerciseEntity;
import com.gymtracker.entity.SetEntryEntity;
import com.gymtracker.model.*;
import com.gymtracker.repository.ExerciseRepository;
import com.gymtracker.repository.SetEntryRepository;
import com.gymtracker.shared.NotFoundException;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Exercise library CRUD and workout logging (tables exercises_master, exercise_sets). */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class WorkoutService {

    private final ExerciseRepository exercises;
    private final SetEntryRepository sets;

    // ---------- exercise library ----------

    public List<Exercise> exercises(BodyPart part) {
        return exercises.findByBodyPartOrderByPositionAscIdAsc(part).stream()
                .map(ExerciseEntity::toRecord)
                .toList();
    }

    public Exercise exercise(BodyPart part, int id) {
        return entity(part, id).toRecord();
    }

    ExerciseEntity entity(BodyPart part, int id) {
        return exercises
                .findByIdAndBodyPart(id, part)
                .orElseThrow(() -> new NotFoundException("No " + part.getDisplayName() + " exercise with id " + id));
    }

    @Transactional
    public Exercise addExercise(BodyPart part, ExerciseForm form) {
        ExerciseEntity exercise = fill(
                ExerciseEntity.builder()
                        .bodyPart(part)
                        .position(exercises.maxPosition(part) + 1)
                        .build(),
                form);
        return exercises.save(exercise).toRecord();
    }

    @Transactional
    public void updateExercise(BodyPart part, int id, ExerciseForm form) {
        fill(entity(part, id), form); // saved when the transaction commits
    }

    /** Deletes the exercise and (by the database's cascade) its logged sets. */
    @Transactional
    public void deleteExercise(BodyPart part, int id) {
        exercises.findByIdAndBodyPart(id, part).ifPresent(exercises::delete);
    }

    private static ExerciseEntity fill(ExerciseEntity exercise, ExerciseForm form) {
        if (form.name() == null || form.name().isBlank())
            throw new IllegalArgumentException("Exercise name is required");
        exercise.setName(form.name().trim());
        exercise.setEquipment(nz(form.equipment()).trim());
        exercise.setTargetSets(form.targetSets() == null ? 3 : Math.max(1, form.targetSets()));
        exercise.setTargetReps(nz(form.targetReps()).trim());
        exercise.setNotes(nz(form.notes()).trim());
        return exercise;
    }

    // ---------- workout log ----------

    /** Sessions of one exercise, newest first. */
    public List<WorkoutSession> history(BodyPart part, int exerciseId) {
        return sessions(records(sets.findForExercise(exerciseId, part)));
    }

    /** Most recent session per exercise id of a body part. */
    public Map<Integer, WorkoutSession> lastSessions(BodyPart part) {
        Map<Integer, List<SetEntry>> byExercise =
                records(sets.findForBodyPart(part)).stream().collect(Collectors.groupingBy(SetEntry::exerciseId));
        Map<Integer, WorkoutSession> out = new HashMap<>();
        byExercise.forEach((id, list) -> out.put(id, sessions(list).get(0)));
        return out;
    }

    /**
     * The last {@code count} days this body part was trained before {@code before}, newest first, each with every
     * exercise of the part done that day and its sets.
     */
    public List<PartSession> recentSessions(BodyPart part, LocalDate before, int count) {
        Map<LocalDate, Map<Integer, List<SetEntry>>> byDate = new LinkedHashMap<>();
        sets.findForBodyPart(part).stream()
                .filter(set -> set.getWorkoutDate().isBefore(before))
                .sorted(Comparator.comparing(SetEntryEntity::getWorkoutDate)
                        .reversed()
                        .thenComparingInt(set -> set.getExercise().getPosition())
                        .thenComparingInt(set -> set.getExercise().getId())
                        .thenComparingInt(SetEntryEntity::getSetNumber))
                .forEach(set -> byDate.computeIfAbsent(set.getWorkoutDate(), date -> new LinkedHashMap<>())
                        .computeIfAbsent(set.getExercise().getId(), id -> new ArrayList<>())
                        .add(set.toRecord()));
        return byDate.entrySet().stream()
                .limit(count)
                .map(day -> new PartSession(
                        day.getKey(),
                        day.getValue().values().stream()
                                .map(list -> new WorkoutSession(day.getKey(), list))
                                .toList()))
                .toList();
    }

    /** Replaces whatever was logged for this exercise on that date. */
    @Transactional
    public void logSession(BodyPart part, int exerciseId, LocalDate date, List<SetInput> input, String notes) {
        entity(part, exerciseId); // 404 if it is not this body part's exercise
        sets.deleteSession(exerciseId, date);
        ExerciseEntity exercise = exercises.getReferenceById(exerciseId);
        int setNumber = 1;
        for (SetInput setInput : input) {
            if (setInput.reps() == null && setInput.weight() == null) continue;
            sets.save(SetEntryEntity.builder()
                    .exercise(exercise)
                    .workoutDate(date)
                    .setNumber(setNumber)
                    .reps(setInput.reps() == null ? 0 : setInput.reps())
                    .weight(setInput.weight() == null ? 0 : setInput.weight())
                    .notes(setNumber == 1 ? nz(notes).trim() : "")
                    .build());
            setNumber++;
        }
    }

    @Transactional
    public void deleteSession(BodyPart part, int exerciseId, LocalDate date) {
        if (exercises.findByIdAndBodyPart(exerciseId, part).isPresent()) sets.deleteSession(exerciseId, date);
    }

    // ---------- calendar / dashboard ----------

    /** Everything logged on a day: body part -> exercise name -> session. */
    public Map<BodyPart, Map<String, WorkoutSession>> day(LocalDate date) {
        List<SetEntryEntity> rows = sets.findForDate(date);
        Map<BodyPart, Map<String, WorkoutSession>> out = new LinkedHashMap<>();
        for (BodyPart part : BodyPart.values()) {
            Map<String, List<SetEntry>> byName = rows.stream()
                    .filter(setEntry -> setEntry.getExercise().getBodyPart() == part)
                    .map(SetEntryEntity::toRecord)
                    .collect(Collectors.groupingBy(SetEntry::exerciseName, LinkedHashMap::new, Collectors.toList()));
            if (byName.isEmpty()) continue;
            Map<String, WorkoutSession> sessions = new LinkedHashMap<>();
            byName.forEach((name, list) -> sessions.put(name, new WorkoutSession(date, list)));
            out.put(part, sessions);
        }
        return out;
    }

    /** Which body parts were trained on each day of the range (inclusive). */
    public Map<LocalDate, Set<BodyPart>> trainedDays(LocalDate from, LocalDate to) {
        Map<LocalDate, Set<BodyPart>> out = new TreeMap<>();
        for (var row : sets.trainedParts(from, to)) {
            out.computeIfAbsent(row.date(), day -> EnumSet.noneOf(BodyPart.class))
                    .add(row.part());
        }
        return out;
    }

    /** Number of sets logged in the range (inclusive). */
    public int setCount(LocalDate from, LocalDate to) {
        return (int) sets.countByWorkoutDateBetween(from, to);
    }

    /** The last date each body part was trained. */
    public Map<BodyPart, LocalDate> lastTrainedByPart() {
        Map<BodyPart, LocalDate> out = new EnumMap<>(BodyPart.class);
        sets.lastTrainedByPart().forEach(row -> out.put(row.part(), row.date()));
        return out;
    }

    private static List<SetEntry> records(List<SetEntryEntity> list) {
        return list.stream().map(SetEntryEntity::toRecord).toList();
    }

    private static List<WorkoutSession> sessions(List<SetEntry> list) {
        return list.stream().collect(Collectors.groupingBy(SetEntry::date)).entrySet().stream()
                .map(dateAndSets -> new WorkoutSession(
                        dateAndSets.getKey(),
                        dateAndSets.getValue().stream()
                                .sorted(Comparator.comparingInt(SetEntry::setNumber))
                                .toList()))
                .sorted(Comparator.comparing(WorkoutSession::date).reversed())
                .toList();
    }

    private static String nz(String text) {
        return text == null ? "" : text;
    }
}
