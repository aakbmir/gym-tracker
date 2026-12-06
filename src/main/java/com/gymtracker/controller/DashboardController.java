package com.gymtracker.controller;

import com.gymtracker.model.BodyPart;
import com.gymtracker.model.DietDayTotal;
import com.gymtracker.model.WeightReport;
import com.gymtracker.service.DietService;
import com.gymtracker.service.WeightService;
import com.gymtracker.service.WorkoutService;
import java.time.LocalDate;
import java.util.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DashboardController {

    private final WorkoutService workouts;
    private final DietService diet;
    private final WeightService weights;

    public DashboardController(WorkoutService workouts, DietService diet, WeightService weights) {
        this.workouts = workouts;
        this.diet = diet;
        this.weights = weights;
    }

    /**
     * Training, diet and weight over the last {@code days} days (today included).
     * Calorie and protein figures are daily averages over the days with food logged.
     */
    public record Period(
            String title,
            LocalDate from,
            int days,
            int daysTrained,
            int sets,
            Map<BodyPart, Integer> parts,
            int daysLogged,
            int avgCalories,
            int caloriePercent,
            long avgProtein,
            Double latestWeight,
            Double weightChange) {}

    @GetMapping({"/", "/dashboard"})
    public String dashboard(Model model) {
        LocalDate today = LocalDate.now();
        var dietToday = diet.day(today);
        int planned = dietToday.plannedCalories();
        WeightReport report = weights.report(planned);
        model.addAttribute("todayWorkout", workouts.day(today));
        model.addAttribute("week", period("This week", 7, today, planned, report));
        model.addAttribute("month", period("This month", 30, today, planned, report));
        model.addAttribute("plannedCalories", planned);
        model.addAttribute("plannedProtein", Math.round(dietToday.plannedProtein()));
        model.addAttribute("weightReport", report);
        return "dashboard";
    }

    private Period period(String title, int days, LocalDate today, int planned, WeightReport report) {
        LocalDate from = today.minusDays(days - 1L);
        var trained = workouts.trainedDays(from, today);
        Map<BodyPart, Integer> parts = new EnumMap<>(BodyPart.class);
        trained.values().forEach(partsOfDay -> partsOfDay.forEach(part -> parts.merge(part, 1, Integer::sum)));

        List<DietDayTotal> eaten = diet.totalsBetween(from, today);
        int avgKcal = (int) Math.round(
                eaten.stream().mapToInt(DietDayTotal::calories).average().orElse(0));
        long avgProtein = Math.round(
                eaten.stream().mapToDouble(DietDayTotal::protein).average().orElse(0));

        // Weight: latest weigh-in, and the change across the weigh-ins inside the period.
        var inPeriod = report.points().stream()
                .filter(point -> !point.date().isBefore(from))
                .toList();
        Double change = inPeriod.size() < 2
                ? null
                : Math.round((inPeriod.get(inPeriod.size() - 1).weight()
                                        - inPeriod.get(0).weight())
                                * 10)
                        / 10.0;

        return new Period(
                title,
                from,
                days,
                trained.size(),
                workouts.setCount(from, today),
                parts,
                eaten.size(),
                avgKcal,
                planned <= 0 ? 0 : Math.round(avgKcal * 100f / planned),
                avgProtein,
                report.latestWeight(),
                change);
    }
}
