package com.gymtracker.web;

import com.gymtracker.service.DietService;
import com.gymtracker.service.WorkoutService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.time.LocalDate;

@Controller
public class DashboardController {

    private final WorkoutService workouts;
    private final DietService diet;

    public DashboardController(WorkoutService workouts, DietService diet) {
        this.workouts = workouts;
        this.diet = diet;
    }

    @GetMapping("/")
    public String dashboard(Model model) {
        LocalDate today = LocalDate.now();
        var week = workouts.trainedDays(today.minusDays(6), today);
        model.addAttribute("daysTrainedThisWeek", week.size());
        model.addAttribute("todayWorkout", workouts.day(today));
        model.addAttribute("lastTrained", workouts.lastTrainedBySplit());
        model.addAttribute("exerciseCount", workouts.exerciseCount());
        model.addAttribute("dietDay", diet.day(today));
        return "dashboard";
    }
}
