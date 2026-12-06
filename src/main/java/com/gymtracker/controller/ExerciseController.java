package com.gymtracker.controller;

import com.gymtracker.model.BodyPart;
import com.gymtracker.model.ExerciseForm;
import com.gymtracker.service.WorkoutService;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** "Add Workouts": CRUD on the exercise library of each body part. */
@Controller
@RequestMapping("/workout/exercises")
public class ExerciseController {

    private final WorkoutService service;

    public ExerciseController(WorkoutService service) {
        this.service = service;
    }

    @GetMapping
    public String index(Model model) {
        Map<BodyPart, Integer> counts = new LinkedHashMap<>();
        for (BodyPart part : BodyPart.values())
            counts.put(part, service.exercises(part).size());
        model.addAttribute("counts", counts);
        return "workouts/index";
    }

    @GetMapping("/{part}")
    public String list(@PathVariable String part, Model model) {
        BodyPart bodyPart = BodyPart.fromSlug(part);
        model.addAttribute("part", bodyPart);
        model.addAttribute("exercises", service.exercises(bodyPart));
        model.addAttribute("lastSessions", service.lastSessions(bodyPart));
        return "workouts/part";
    }

    @PostMapping("/{part}/add")
    public String add(@PathVariable String part, @ModelAttribute ExerciseForm form, RedirectAttributes redirect) {
        BodyPart bodyPart = BodyPart.fromSlug(part);
        var exercise = service.addExercise(bodyPart, form);
        redirect.addFlashAttribute("flash", "Added \"" + exercise.name() + "\" to " + bodyPart.getDisplayName() + ".");
        return "redirect:/workout/exercises/" + bodyPart.getSlug();
    }

    @PostMapping("/{part}/{id}/edit")
    public String update(
            @PathVariable String part,
            @PathVariable int id,
            @ModelAttribute ExerciseForm form,
            RedirectAttributes redirect) {
        BodyPart bodyPart = BodyPart.fromSlug(part);
        service.updateExercise(bodyPart, id, form);
        redirect.addFlashAttribute("flash", "Saved changes to \"" + form.name() + "\".");
        return "redirect:/workout/exercises/" + bodyPart.getSlug();
    }

    @PostMapping("/{part}/{id}/delete")
    public String delete(@PathVariable String part, @PathVariable int id, RedirectAttributes redirect) {
        BodyPart bodyPart = BodyPart.fromSlug(part);
        String name = service.exercise(bodyPart, id).name();
        service.deleteExercise(bodyPart, id);
        redirect.addFlashAttribute("flash", "Deleted \"" + name + "\".");
        return "redirect:/workout/exercises/" + bodyPart.getSlug();
    }
}
