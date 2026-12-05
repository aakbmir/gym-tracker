package com.gymtracker.web;

import com.gymtracker.model.*;
import com.gymtracker.service.WorkoutPlanService;
import com.gymtracker.service.WorkoutService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.*;

/** "Track Workout": pick the body parts to train, choose exercises, then log sets per exercise. */
@Controller
@RequestMapping("/track")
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
    public String index(@RequestParam(required = false) List<String> parts,
                        @RequestParam(required = false) String part, Model model) {
        LocalDate today = LocalDate.now();
        int[] progress = plans.progress(today);
        model.addAttribute("planDone", progress[0]);
        model.addAttribute("planTotal", progress[1]);
        model.addAttribute("plannedIds", plans.plannedIds(today));

        Set<BodyPart> selected = EnumSet.noneOf(BodyPart.class);
        if (parts != null) parts.stream().filter(s -> s != null && !s.isBlank()).map(String::trim)
                .forEach(s -> selected.add(BodyPart.fromSlug(s)));
        if (part != null && !part.isBlank()) selected.add(BodyPart.fromSlug(part));

        Map<BodyPart, String> toggleLinks = new LinkedHashMap<>();
        for (BodyPart p : BodyPart.values()) {
            Set<BodyPart> next = EnumSet.noneOf(BodyPart.class);
            next.addAll(selected);
            if (!next.remove(p)) next.add(p);
            toggleLinks.put(p, slugs(next));
        }
        Map<BodyPart, List<Exercise>> exercises = new LinkedHashMap<>();
        Map<BodyPart, Map<Integer, WorkoutSession>> last = new LinkedHashMap<>();
        for (BodyPart p : selected) {
            exercises.put(p, service.exercises(p));
            last.put(p, service.lastSessions(p));
        }
        model.addAttribute("selectedParts", selected);
        model.addAttribute("toggleLinks", toggleLinks);
        model.addAttribute("exercisesByPart", exercises);
        model.addAttribute("lastByPart", last);
        return "track/index";
    }

    private static String slugs(Collection<BodyPart> parts) {
        return String.join(",", parts.stream().map(BodyPart::getSlug).toList());
    }

    @GetMapping("/{part}/{id}")
    public String detail(@PathVariable String part, @PathVariable int id,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                         Model model) {
        BodyPart bp = BodyPart.fromSlug(part);
        LocalDate day = date == null ? LocalDate.now() : date;
        Exercise ex = service.exercise(bp, id);
        List<WorkoutSession> history = service.history(bp, id);

        WorkoutSession onDay = history.stream().filter(s -> s.date().equals(day)).findFirst().orElse(null);
        WorkoutSession previous = history.stream().filter(s -> s.date().isBefore(day)).findFirst().orElse(null);

        // Pre-fill the form: what was logged that day, else last session's numbers, else blank rows.
        List<SetInput> rows = new ArrayList<>();
        WorkoutSession source = onDay != null ? onDay : previous;
        if (source != null) {
            source.sets().forEach(s -> rows.add(new SetInput(s.reps(), s.weight())));
        } else {
            for (int i = 0; i < Math.max(1, ex.targetSets()); i++) rows.add(new SetInput(null, null));
        }

        model.addAttribute("part", bp);
        model.addAttribute("exercise", ex);
        model.addAttribute("date", day);
        model.addAttribute("history", history);
        model.addAttribute("onDay", onDay);
        model.addAttribute("previous", previous);
        model.addAttribute("rows", rows);
        model.addAttribute("inPlan", plans.isPlanned(day, id));
        model.addAttribute("prefilledFromPrevious", onDay == null && previous != null);
        model.addAttribute("bestWeight", history.stream().mapToDouble(WorkoutSession::topWeight).max().orElse(0));
        model.addAttribute("bestVolume", history.stream().mapToDouble(WorkoutSession::totalVolume).max().orElse(0));
        return "track/detail";
    }

    @PostMapping("/{part}/{id}")
    public String log(@PathVariable String part, @PathVariable int id,
                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                      @RequestParam(name = "reps", required = false) List<String> reps,
                      @RequestParam(name = "weight", required = false) List<String> weights,
                      @RequestParam(required = false) String notes,
                      RedirectAttributes ra) {
        BodyPart bp = BodyPart.fromSlug(part);
        List<SetInput> sets = new ArrayList<>();
        int n = Math.max(reps == null ? 0 : reps.size(), weights == null ? 0 : weights.size());
        for (int i = 0; i < n; i++) {
            sets.add(new SetInput(parseInt(get(reps, i)), parseDouble(get(weights, i))));
        }
        service.logSession(bp, id, date, sets, notes);
        long saved = sets.stream().filter(s -> s.reps() != null || s.weight() != null).count();
        boolean ticked = saved > 0 && plans.markCompletedIfPlanned(date, id);
        ra.addFlashAttribute("flash", saved == 0 ? "Cleared the log for this day."
                : "Saved " + saved + " set" + (saved == 1 ? "" : "s") + " for " + date + "."
                  + (ticked ? " Marked done in today's workout." : ""));
        return "redirect:/track/" + bp.getSlug() + "/" + id + "?date=" + date;
    }

    @PostMapping("/{part}/{id}/delete-session")
    public String deleteSession(@PathVariable String part, @PathVariable int id,
                                @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                RedirectAttributes ra) {
        BodyPart bp = BodyPart.fromSlug(part);
        service.deleteSession(bp, id, date);
        ra.addFlashAttribute("flash", "Deleted the session of " + date + ".");
        return "redirect:/track/" + bp.getSlug() + "/" + id;
    }

    private static String get(List<String> list, int i) {
        return list != null && i < list.size() ? list.get(i) : null;
    }

    private static Integer parseInt(String s) {
        Double d = parseDouble(s);
        return d == null ? null : (int) Math.round(d);
    }

    private static Double parseDouble(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return Double.parseDouble(s.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
