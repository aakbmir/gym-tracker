package com.gymtracker.web;

import com.gymtracker.model.BodyPart;
import com.gymtracker.model.ExerciseForm;
import com.gymtracker.service.WorkoutService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.LinkedHashMap;
import java.util.Map;

/** "Add Workouts": CRUD on the exercise library of each body part. */
@Controller
@RequestMapping("/workouts")
public class ExerciseController {

    private final WorkoutService service;

    public ExerciseController(WorkoutService service) {
        this.service = service;
    }

    @GetMapping
    public String index(Model model) {
        Map<BodyPart, Integer> counts = new LinkedHashMap<>();
        for (BodyPart p : BodyPart.values()) counts.put(p, service.exercises(p).size());
        model.addAttribute("counts", counts);
        return "workouts/index";
    }

    @GetMapping("/{part}")
    public String list(@PathVariable String part, Model model) {
        BodyPart bp = BodyPart.fromSlug(part);
        model.addAttribute("part", bp);
        model.addAttribute("exercises", service.exercises(bp));
        model.addAttribute("lastSessions", service.lastSessions(bp));
        return "workouts/part";
    }

    @PostMapping("/{part}")
    public String add(@PathVariable String part, @ModelAttribute ExerciseForm form, RedirectAttributes ra) {
        BodyPart bp = BodyPart.fromSlug(part);
        var ex = service.addExercise(bp, form);
        ra.addFlashAttribute("flash", "Added \"" + ex.name() + "\" to " + bp.getDisplayName() + ".");
        return "redirect:/workouts/" + bp.getSlug();
    }

    @PostMapping("/{part}/{id}")
    public String update(@PathVariable String part, @PathVariable int id, @ModelAttribute ExerciseForm form,
                         RedirectAttributes ra) {
        BodyPart bp = BodyPart.fromSlug(part);
        service.updateExercise(bp, id, form);
        ra.addFlashAttribute("flash", "Saved changes to \"" + form.name() + "\".");
        return "redirect:/workouts/" + bp.getSlug();
    }

    @PostMapping("/{part}/{id}/delete")
    public String delete(@PathVariable String part, @PathVariable int id, RedirectAttributes ra) {
        BodyPart bp = BodyPart.fromSlug(part);
        String name = service.exercise(bp, id).name();
        service.deleteExercise(bp, id);
        ra.addFlashAttribute("flash", "Deleted \"" + name + "\".");
        return "redirect:/workouts/" + bp.getSlug();
    }
}
