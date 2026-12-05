package com.gymtracker.web;

import com.gymtracker.model.BodyPart;
import com.gymtracker.service.DietService;
import com.gymtracker.service.WorkoutService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Month calendar of training days and calories, plus a per-day detail page. */
@Controller
public class CalendarController {

    public record Cell(LocalDate date, boolean inMonth, Set<BodyPart> parts, Integer calories) {}

    private final WorkoutService workouts;
    private final DietService diet;

    public CalendarController(WorkoutService workouts, DietService diet) {
        this.workouts = workouts;
        this.diet = diet;
    }

    @GetMapping("/calendar")
    public String calendar(@RequestParam(required = false) String month, Model model) {
        YearMonth ym = month == null || month.isBlank() ? YearMonth.now() : YearMonth.parse(month);
        LocalDate start = ym.atDay(1).with(DayOfWeek.MONDAY);
        if (start.isAfter(ym.atDay(1))) start = start.minusWeeks(1);
        LocalDate end = ym.atEndOfMonth().with(DayOfWeek.SUNDAY);
        if (end.isBefore(ym.atEndOfMonth())) end = end.plusWeeks(1);

        var trained = workouts.trainedDays(start, end);
        var calories = diet.caloriesBetween(start, end);
        List<List<Cell>> weeks = new ArrayList<>();
        for (LocalDate d = start; !d.isAfter(end); d = d.plusWeeks(1)) {
            List<Cell> week = new ArrayList<>();
            for (int i = 0; i < 7; i++) {
                LocalDate day = d.plusDays(i);
                week.add(new Cell(day, YearMonth.from(day).equals(ym),
                        trained.getOrDefault(day, Set.of()), calories.get(day)));
            }
            weeks.add(week);
        }
        long trainedInMonth = trained.keySet().stream().filter(d -> YearMonth.from(d).equals(ym)).count();

        model.addAttribute("month", ym);
        model.addAttribute("monthLabel", ym.format(DateTimeFormatter.ofPattern("MMMM yyyy")));
        model.addAttribute("prevMonth", ym.minusMonths(1));
        model.addAttribute("nextMonth", ym.plusMonths(1));
        model.addAttribute("weeks", weeks);
        model.addAttribute("trainedInMonth", trainedInMonth);
        return "calendar";
    }

    @GetMapping("/day/{date}")
    public String day(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, Model model) {
        if (date.equals(LocalDate.now())) return "redirect:/today"; // today opens Today's Workout
        model.addAttribute("date", date);
        model.addAttribute("workout", workouts.day(date));
        model.addAttribute("dietDay", diet.day(date));
        return "day";
    }
}
