package com.gymtracker.controller;

import com.gymtracker.model.*;
import com.gymtracker.service.WorkoutPlanService;
import com.gymtracker.service.WorkoutService;
import java.time.LocalDate;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** "Track Workout": pick the body parts to train, choose exercises, then log sets per exercise. */
@Controller
@RequestMapping("/workout/log")
public class TrackController {

    private final WorkoutService service;
    private final WorkoutPlanService plans;

    public TrackController(WorkoutService service, WorkoutPlanService plans) {
        this.service = service;
        this.plans = plans;
    }

    /**
     * Pick any body parts (one, two or more), each on its own. {@code ?parts=chest,triceps}; {@code ?part=chest}
     * is accepted too. Each picker tile links to the same page with that part added or removed.
     */
    @GetMapping
    public String index(
            @RequestParam(required = false) List<String> parts,
            @RequestParam(required = false) String part,
            Model model) {
        LocalDate today = LocalDate.now();
        int[] progress = plans.progress(today);
        model.addAttribute("planDone", progress[0]);
        model.addAttribute("planTotal", progress[1]);
        model.addAttribute("plannedIds", plans.plannedIds(today));

        Set<BodyPart> selected = EnumSet.noneOf(BodyPart.class);
        if (parts != null)
            parts.stream()
                    .filter(slug -> slug != null && !slug.isBlank())
                    .map(String::trim)
                    .forEach(slug -> selected.add(BodyPart.fromSlug(slug)));
        if (part != null && !part.isBlank()) selected.add(BodyPart.fromSlug(part));

        Map<BodyPart, String> toggleLinks = new LinkedHashMap<>();
        for (BodyPart bodyPart : BodyPart.values()) {
            Set<BodyPart> next = EnumSet.noneOf(BodyPart.class);
            next.addAll(selected);
            if (!next.remove(bodyPart)) next.add(bodyPart);
            toggleLinks.put(bodyPart, slugs(next));
        }
        Map<BodyPart, List<Exercise>> exercises = new LinkedHashMap<>();
        Map<BodyPart, Map<Integer, WorkoutSession>> last = new LinkedHashMap<>();
        for (BodyPart bodyPart : selected) {
            exercises.put(bodyPart, service.exercises(bodyPart));
            last.put(bodyPart, service.lastSessions(bodyPart));
        }
        model.addAttribute("selectedParts", selected);
        model.addAttribute("recent", TodayWorkoutController.recent(service, selected, today));
        model.addAttribute("toggleLinks", toggleLinks);
        model.addAttribute("exercisesByPart", exercises);
        model.addAttribute("lastByPart", last);
        return "track/index";
    }

    private static String slugs(Collection<BodyPart> parts) {
        return String.join(",", parts.stream().map(BodyPart::getSlug).toList());
    }

    @GetMapping("/{part}/{id}")
    public String detail(
            @PathVariable String part,
            @PathVariable int id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            Model model) {
        BodyPart bodyPart = BodyPart.fromSlug(part);
        LocalDate day = date == null ? LocalDate.now() : date;
        Exercise exercise = service.exercise(bodyPart, id);
        List<WorkoutSession> history = service.history(bodyPart, id);

        WorkoutSession onDay = history.stream()
                .filter(session -> session.date().equals(day))
                .findFirst()
                .orElse(null);
        WorkoutSession previous = history.stream()
                .filter(session -> session.date().isBefore(day))
                .findFirst()
                .orElse(null);

        // Pre-fill the form: what was logged that day, else last session's numbers, else blank rows.
        List<SetInput> rows = new ArrayList<>();
        WorkoutSession source = onDay != null ? onDay : previous;
        if (source != null) {
            source.sets().forEach(set -> rows.add(new SetInput(set.reps(), set.weight())));
        } else {
            for (int setIndex = 0; setIndex < Math.max(1, exercise.targetSets()); setIndex++)
                rows.add(new SetInput(null, null));
        }

        model.addAttribute("part", bodyPart);
        model.addAttribute("exercise", exercise);
        model.addAttribute("date", day);
        model.addAttribute("history", history);
        model.addAttribute("onDay", onDay);
        model.addAttribute("previous", previous);
        model.addAttribute("rows", rows);
        model.addAttribute("inPlan", plans.isPlanned(day, id));
        model.addAttribute("prefilledFromPrevious", onDay == null && previous != null);
        model.addAttribute(
                "bestWeight",
                history.stream().mapToDouble(WorkoutSession::topWeight).max().orElse(0));
        model.addAttribute(
                "bestVolume",
                history.stream().mapToDouble(WorkoutSession::totalVolume).max().orElse(0));
        return "track/detail";
    }

    @PostMapping("/{part}/{id}/save")
    public String log(
            @PathVariable String part,
            @PathVariable int id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(name = "reps", required = false) List<String> reps,
            @RequestParam(name = "weight", required = false) List<String> weights,
            @RequestParam(required = false) String notes,
            RedirectAttributes redirect) {
        BodyPart bodyPart = BodyPart.fromSlug(part);
        List<SetInput> sets = new ArrayList<>();
        int rowCount = Math.max(reps == null ? 0 : reps.size(), weights == null ? 0 : weights.size());
        for (int setIndex = 0; setIndex < rowCount; setIndex++) {
            sets.add(new SetInput(parseInt(get(reps, setIndex)), parseDouble(get(weights, setIndex))));
        }
        service.logSession(bodyPart, id, date, sets, notes);
        long saved = sets.stream()
                .filter(set -> set.reps() != null || set.weight() != null)
                .count();
        if (saved > 0) plans.markCompleted(date, id);
        String exerciseName = service.exercise(bodyPart, id).name();
        redirect.addFlashAttribute(
                "flash",
                saved == 0
                        ? "Cleared the log of " + exerciseName + "."
                        : "Saved " + saved + " set" + (saved == 1 ? "" : "s") + " of " + exerciseName
                                + " — marked done.");
        // Back to that day's workout, ready for the next exercise.
        return date.equals(LocalDate.now()) ? "redirect:/workout/today" : "redirect:/workout/today?date=" + date;
    }

    @PostMapping("/{part}/{id}/delete-session")
    public String deleteSession(
            @PathVariable String part,
            @PathVariable int id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            RedirectAttributes redirect) {
        BodyPart bodyPart = BodyPart.fromSlug(part);
        service.deleteSession(bodyPart, id, date);
        redirect.addFlashAttribute("flash", "Deleted the session of " + date + ".");
        return "redirect:/workout/log/" + bodyPart.getSlug() + "/" + id;
    }

    private static String get(List<String> list, int index) {
        return list != null && index < list.size() ? list.get(index) : null;
    }

    private static Integer parseInt(String text) {
        Double number = parseDouble(text);
        return number == null ? null : (int) Math.round(number);
    }

    private static Double parseDouble(String text) {
        if (text == null || text.isBlank()) return null;
        try {
            return Double.parseDouble(text.trim().replace(',', '.'));
        } catch (NumberFormatException notANumber) {
            return null;
        }
    }
}
