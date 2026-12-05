package com.gymtracker.service;

import com.gymtracker.entity.ExerciseEntity;
import com.gymtracker.entity.SetEntryEntity;
import com.gymtracker.model.*;
import com.gymtracker.repository.ExerciseRepository;
import com.gymtracker.repository.SetEntryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/** Exercise library CRUD and workout logging (tables exercise, set_entry). */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class WorkoutService {

    private final ExerciseRepository exercises;
    private final SetEntryRepository sets;

    // ---------- exercise library ----------

    public List<Exercise> exercises(BodyPart part) {
        return exercises.findByBodyPartOrderByPositionAscIdAsc(part).stream().map(ExerciseEntity::toRecord).toList();
    }

    public Exercise exercise(BodyPart part, int id) {
        return entity(part, id).toRecord();
    }

    ExerciseEntity entity(BodyPart part, int id) {
        return exercises.findByIdAndBodyPart(id, part)
                .orElseThrow(() -> new NotFoundException("No " + part.getDisplayName() + " exercise with id " + id));
    }

    @Transactional
    public Exercise addExercise(BodyPart part, ExerciseForm form) {
        ExerciseEntity e = fill(ExerciseEntity.builder().bodyPart(part).position(exercises.maxPosition(part) + 1).build(), form);
        return exercises.save(e).toRecord();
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

    private static ExerciseEntity fill(ExerciseEntity e, ExerciseForm f) {
        if (f.name() == null || f.name().isBlank()) throw new IllegalArgumentException("Exercise name is required");
        e.setName(f.name().trim());
        e.setEquipment(nz(f.equipment()).trim());
        e.setTargetSets(f.targetSets() == null ? 3 : Math.max(1, f.targetSets()));
        e.setTargetReps(nz(f.targetReps()).trim());
        e.setNotes(nz(f.notes()).trim());
        return e;
    }

    // ---------- workout log ----------

    /** Sessions of one exercise, newest first. */
    public List<WorkoutSession> history(BodyPart part, int exerciseId) {
        return sessions(records(sets.findForExercise(exerciseId, part)));
    }

    /** Most recent session per exercise id of a body part. */
    public Map<Integer, WorkoutSession> lastSessions(BodyPart part) {
        Map<Integer, List<SetEntry>> byExercise = records(sets.findForBodyPart(part)).stream()
                .collect(Collectors.groupingBy(SetEntry::exerciseId));
        Map<Integer, WorkoutSession> out = new HashMap<>();
        byExercise.forEach((id, list) -> out.put(id, sessions(list).get(0)));
        return out;
    }

    /** Replaces whatever was logged for this exercise on that date. */
    @Transactional
    public void logSession(BodyPart part, int exerciseId, LocalDate date, List<SetInput> input, String notes) {
        entity(part, exerciseId); // 404 if it is not this body part's exercise
        sets.deleteSession(exerciseId, date);
        ExerciseEntity exercise = exercises.getReferenceById(exerciseId);
        int n = 1;
        for (SetInput in : input) {
            if (in.reps() == null && in.weight() == null) continue;
            sets.save(SetEntryEntity.builder()
                    .exercise(exercise).workoutDate(date).setNumber(n)
                    .reps(in.reps() == null ? 0 : in.reps())
                    .weight(in.weight() == null ? 0 : in.weight())
                    .notes(n == 1 ? nz(notes).trim() : "")
                    .build());
            n++;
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
            Map<String, List<SetEntry>> byName = rows.stream().filter(s -> s.getExercise().getBodyPart() == part)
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
        for (var r : sets.trainedParts(from, to)) {
            out.computeIfAbsent(r.date(), d -> EnumSet.noneOf(BodyPart.class)).add(r.part());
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
        sets.lastTrainedByPart().forEach(r -> out.put(r.part(), r.date()));
        return out;
    }

    public int exerciseCount() {
        return (int) exercises.count();
    }

    private static List<SetEntry> records(List<SetEntryEntity> list) {
        return list.stream().map(SetEntryEntity::toRecord).toList();
    }

    private static List<WorkoutSession> sessions(List<SetEntry> list) {
        return list.stream()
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
