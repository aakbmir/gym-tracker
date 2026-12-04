package com.gymtracker.service;

import com.gymtracker.model.*;
import com.gymtracker.repository.BodyPartBook;
import com.gymtracker.repository.WorkoutRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/** Exercise library CRUD and workout logging. Synchronized: every call is read-modify-write on a file. */
@Service
public class WorkoutService {

    private final WorkoutRepository repo;

    public WorkoutService(WorkoutRepository repo) {
        this.repo = repo;
    }

    // ---------- exercise library ----------

    public synchronized List<Exercise> exercises(BodyPart part) {
        return repo.load(part).exercises();
    }

    public synchronized Exercise exercise(BodyPart part, int id) {
        return repo.load(part).exercises().stream().filter(e -> e.id() == id).findFirst()
                .orElseThrow(() -> new NotFoundException("No " + part.getDisplayName() + " exercise with id " + id));
    }

    public synchronized Exercise addExercise(BodyPart part, ExerciseForm form) {
        BodyPartBook book = repo.load(part);
        int id = book.exercises().stream().mapToInt(Exercise::id).max().orElse(0) + 1;
        Exercise ex = toExercise(id, form);
        book.exercises().add(ex);
        repo.save(book);
        return ex;
    }

    public synchronized void updateExercise(BodyPart part, int id, ExerciseForm form) {
        BodyPartBook book = repo.load(part);
        Exercise updated = toExercise(id, form);
        boolean found = false;
        for (int i = 0; i < book.exercises().size(); i++) {
            if (book.exercises().get(i).id() == id) {
                book.exercises().set(i, updated);
                found = true;
            }
        }
        if (!found) throw new NotFoundException("No exercise with id " + id);
        // keep the name column of the log in step with the library
        book.log().replaceAll(s -> s.exerciseId() == id
                ? new SetEntry(s.date(), id, updated.name(), s.setNumber(), s.reps(), s.weight(), s.notes())
                : s);
        repo.save(book);
    }

    public synchronized void deleteExercise(BodyPart part, int id) {
        BodyPartBook book = repo.load(part);
        book.exercises().removeIf(e -> e.id() == id);
        book.log().removeIf(s -> s.exerciseId() == id);
        repo.save(book);
    }

    private static Exercise toExercise(int id, ExerciseForm f) {
        if (f.name() == null || f.name().isBlank()) throw new IllegalArgumentException("Exercise name is required");
        return new Exercise(id, f.name().trim(), trim(f.equipment()),
                f.targetSets() == null ? 3 : Math.max(1, f.targetSets()), trim(f.targetReps()), trim(f.notes()));
    }

    // ---------- workout log ----------

    /** Sessions of one exercise, newest first. */
    public synchronized List<WorkoutSession> history(BodyPart part, int exerciseId) {
        return sessions(repo.load(part).log().stream().filter(s -> s.exerciseId() == exerciseId).toList());
    }

    /** Most recent session per exercise id of a body part. */
    public synchronized Map<Integer, WorkoutSession> lastSessions(BodyPart part) {
        Map<Integer, List<SetEntry>> byExercise = repo.load(part).log().stream()
                .collect(Collectors.groupingBy(SetEntry::exerciseId));
        Map<Integer, WorkoutSession> out = new HashMap<>();
        byExercise.forEach((id, sets) -> out.put(id, sessions(sets).get(0)));
        return out;
    }

    /** Replaces whatever was logged for this exercise on that date. */
    public synchronized void logSession(BodyPart part, int exerciseId, LocalDate date, List<SetInput> sets, String notes) {
        BodyPartBook book = repo.load(part);
        Exercise ex = book.exercises().stream().filter(e -> e.id() == exerciseId).findFirst()
                .orElseThrow(() -> new NotFoundException("No exercise with id " + exerciseId));
        book.log().removeIf(s -> s.exerciseId() == exerciseId && s.date().equals(date));
        int n = 1;
        for (SetInput in : sets) {
            if (in.reps() == null && in.weight() == null) continue;
            book.log().add(new SetEntry(date, exerciseId, ex.name(), n,
                    in.reps() == null ? 0 : in.reps(), in.weight() == null ? 0 : in.weight(),
                    n == 1 ? trim(notes) : ""));
            n++;
        }
        repo.save(book);
    }

    public synchronized void deleteSession(BodyPart part, int exerciseId, LocalDate date) {
        BodyPartBook book = repo.load(part);
        book.log().removeIf(s -> s.exerciseId() == exerciseId && s.date().equals(date));
        repo.save(book);
    }

    // ---------- calendar / dashboard ----------

    /** Everything logged on a day: body part -> exercise name -> session. */
    public synchronized Map<BodyPart, Map<String, WorkoutSession>> day(LocalDate date) {
        Map<BodyPart, Map<String, WorkoutSession>> out = new LinkedHashMap<>();
        for (BodyPart part : BodyPart.values()) {
            Map<String, WorkoutSession> exercises = new LinkedHashMap<>();
            repo.load(part).log().stream()
                    .filter(s -> s.date().equals(date))
                    .collect(Collectors.groupingBy(SetEntry::exerciseName, LinkedHashMap::new, Collectors.toList()))
                    .forEach((name, sets) -> exercises.put(name, new WorkoutSession(date,
                            sets.stream().sorted(Comparator.comparingInt(SetEntry::setNumber)).toList())));
            if (!exercises.isEmpty()) out.put(part, exercises);
        }
        return out;
    }

    /** Which body parts were trained on each day of the range (inclusive). */
    public synchronized Map<LocalDate, Set<BodyPart>> trainedDays(LocalDate from, LocalDate to) {
        Map<LocalDate, Set<BodyPart>> out = new TreeMap<>();
        for (BodyPart part : BodyPart.values()) {
            for (SetEntry s : repo.load(part).log()) {
                if (!s.date().isBefore(from) && !s.date().isAfter(to)) {
                    out.computeIfAbsent(s.date(), d -> EnumSet.noneOf(BodyPart.class)).add(part);
                }
            }
        }
        return out;
    }

    public synchronized Map<TrainingSplit, LocalDate> lastTrainedBySplit() {
        Map<TrainingSplit, LocalDate> out = new EnumMap<>(TrainingSplit.class);
        for (BodyPart part : BodyPart.values()) {
            repo.load(part).log().stream().map(SetEntry::date).max(Comparator.naturalOrder())
                    .ifPresent(d -> out.merge(part.getSplit(), d, (a, b) -> a.isAfter(b) ? a : b));
        }
        return out;
    }

    public synchronized int exerciseCount() {
        return Arrays.stream(BodyPart.values()).mapToInt(p -> repo.load(p).exercises().size()).sum();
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

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }
}
