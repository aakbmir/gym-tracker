package com.gymtracker.controller;

import com.gymtracker.model.BodyPart;
import com.gymtracker.model.PlannedExercise;
import com.gymtracker.service.WorkoutPlanService;
import java.time.LocalDate;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** "Today's Workout": only the exercises picked in Track Workout, each with a done tick. */
@Controller
@RequestMapping("/workout/today")
public class TodayWorkoutController {

    private final WorkoutPlanService plans;

    public TodayWorkoutController(WorkoutPlanService plans) {
        this.plans = plans;
    }

    @GetMapping
    public String page(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            Model model) {
        LocalDate day = date == null ? LocalDate.now() : date;
        Map<BodyPart, List<PlannedExercise>> plan = plans.plan(day);
        int[] progress = plans.progress(day);
        model.addAttribute("date", day);
        model.addAttribute("isToday", day.equals(LocalDate.now()));
        model.addAttribute("plan", plan);
        model.addAttribute("planParts", plan.keySet());
        model.addAttribute(
                "planPartSlugs",
                String.join(",", plan.keySet().stream().map(BodyPart::getSlug).toList()));
        model.addAttribute("doneCount", progress[0]);
        model.addAttribute("totalCount", progress[1]);
        return "today";
    }

    /** From Track Workout: save the ticked exercises for the chosen body parts and open the day's workout. */
    @PostMapping("/choose")
    public String choose(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(name = "parts") List<String> parts,
            @RequestParam(name = "exerciseIds", required = false) List<Integer> exerciseIds,
            RedirectAttributes redirect) {
        List<BodyPart> bodyParts = parts.stream().map(BodyPart::fromSlug).toList();
        List<Integer> ids = exerciseIds == null ? List.of() : exerciseIds;
        plans.choose(date, bodyParts, ids);
        if (ids.isEmpty()) {
            redirect.addFlashAttribute("flash", "No exercises selected — nothing added for these body parts.");
        } else {
            redirect.addFlashAttribute(
                    "flash", ids.size() + " exercise" + (ids.size() == 1 ? "" : "s") + " in your workout. Let's go!");
        }
        return redirect(date);
    }

    @PostMapping("/tick")
    @ResponseBody
    public Map<String, Object> toggle(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam int exerciseId,
            @RequestParam boolean completed) {
        int[] r = plans.setCompleted(date, exerciseId, completed);
        return Map.of("done", r[0], "total", r[1]);
    }

    @PostMapping("/remove")
    public String remove(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam int exerciseId,
            RedirectAttributes redirect) {
        plans.remove(date, exerciseId);
        redirect.addFlashAttribute("flash", "Removed from the workout.");
        return redirect(date);
    }

    @PostMapping("/clear")
    public String clear(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, RedirectAttributes redirect) {
        plans.clear(date);
        redirect.addFlashAttribute("flash", "Cleared the workout. Your logged sets are kept.");
        return "redirect:/workout/log";
    }

    private static String redirect(LocalDate date) {
        return date.equals(LocalDate.now()) ? "redirect:/workout/today" : "redirect:/workout/today?date=" + date;
    }
}
