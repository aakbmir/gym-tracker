package com.gymtracker.controller;

import com.gymtracker.model.DietDay;
import com.gymtracker.model.DietDayTotal;
import com.gymtracker.service.DietService;
import com.gymtracker.service.WeightService;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** "Diet History": total calories and macros eaten each day, against the plan. */
@Controller
public class DietHistoryController {

    /** Selectable ranges in days; 0 = everything. */
    static final List<Integer> RANGES = List.of(7, 30, 90, 0);

    private final DietService diet;

    public DietHistoryController(DietService diet) {
        this.diet = diet;
    }

    public record WeekSummary(
            LocalDate start, int days, int avgCalories, long avgProtein, long avgCarbs, long avgFat, int percent) {}

    @GetMapping("/diet/history")
    public String history(@RequestParam(defaultValue = "30") int range, Model model) {
        int rangeDays = RANGES.contains(range) ? range : 30;
        LocalDate today = LocalDate.now();
        // Today is left out until it is over: a half-eaten day would pull the averages down.
        LocalDate last = today.minusDays(1);
        LocalDate from = last.minusDays(rangeDays == 0 ? 6 : rangeDays - 1);
        if (rangeDays == 0) {
            LocalDate first = diet.firstLogDate().orElse(last);
            if (first.isBefore(from)) from = first;
        }
        List<DietDayTotal> days = diet.totalsBetween(from, last);
        DietDay plan = diet.day(today);
        int planned = plan.plannedCalories();

        int logged = days.size();
        double avgKcal =
                days.stream().mapToInt(DietDayTotal::calories).average().orElse(0);
        double avgProtein =
                days.stream().mapToDouble(DietDayTotal::protein).average().orElse(0);
        double avgCarbs =
                days.stream().mapToDouble(DietDayTotal::carbs).average().orElse(0);
        double avgFat = days.stream().mapToDouble(DietDayTotal::fat).average().orElse(0);
        long onPlan = days.stream()
                .filter(day -> Math.abs(day.percentOf(planned) - 100) <= 10)
                .count();

        // Week by week (Monday start), newest first.
        Map<LocalDate, List<DietDayTotal>> byWeek = new TreeMap<>(Comparator.reverseOrder());
        for (DietDayTotal day : days)
            byWeek.computeIfAbsent(WeightService.weekStart(day.date()), week -> new ArrayList<>())
                    .add(day);
        List<WeekSummary> weeks = new ArrayList<>();
        byWeek.forEach((start, list) -> {
            int avg = (int) Math.round(
                    list.stream().mapToInt(DietDayTotal::calories).average().orElse(0));
            double protein =
                    list.stream().mapToDouble(DietDayTotal::protein).average().orElse(0);
            double carbs =
                    list.stream().mapToDouble(DietDayTotal::carbs).average().orElse(0);
            double fat = list.stream().mapToDouble(DietDayTotal::fat).average().orElse(0);
            weeks.add(new WeekSummary(
                    start,
                    list.size(),
                    avg,
                    Math.round(protein),
                    Math.round(carbs),
                    Math.round(fat),
                    planned == 0 ? 0 : Math.round(avg * 100f / planned)));
        });

        List<Map<String, Object>> chart = new ArrayList<>();
        Map<LocalDate, DietDayTotal> byDate = new HashMap<>();
        days.forEach(day -> byDate.put(day.date(), day));
        for (LocalDate date = from; !date.isAfter(last); date = date.plusDays(1)) {
            DietDayTotal dayTotal = byDate.get(date);
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("date", date.toString());
            point.put("kcal", dayTotal == null ? null : dayTotal.calories());
            if (dayTotal != null) {
                point.put("protein", Math.round(dayTotal.protein()));
                point.put("carbs", Math.round(dayTotal.carbs()));
                point.put("fat", Math.round(dayTotal.fat()));
            }
            chart.add(point);
        }

        List<DietDayTotal> newestFirst = new ArrayList<>(days);
        Collections.reverse(newestFirst);
        model.addAttribute("range", rangeDays);
        model.addAttribute("ranges", RANGES);
        model.addAttribute("from", from);
        model.addAttribute("spanDays", ChronoUnit.DAYS.between(from, last) + 1);
        model.addAttribute("days", newestFirst);
        model.addAttribute("weeks", weeks);
        model.addAttribute("planned", planned);
        model.addAttribute("plannedProtein", Math.round(plan.plannedProtein()));
        model.addAttribute("logged", logged);
        model.addAttribute("avgKcal", (int) Math.round(avgKcal));
        model.addAttribute("avgProtein", Math.round(avgProtein));
        model.addAttribute("avgCarbs", Math.round(avgCarbs));
        model.addAttribute("avgFat", Math.round(avgFat));
        model.addAttribute("plannedCarbs", Math.round(plan.plannedCarbs()));
        model.addAttribute("plannedFat", Math.round(plan.plannedFat()));
        model.addAttribute("onPlan", onPlan);
        model.addAttribute("chartData", Map.of("days", chart, "planned", planned));
        return "diet/history";
    }
}
