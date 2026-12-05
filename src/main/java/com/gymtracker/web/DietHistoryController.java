package com.gymtracker.web;

import com.gymtracker.model.DietDay;
import com.gymtracker.model.DietDayTotal;
import com.gymtracker.service.DietService;
import com.gymtracker.service.WeightService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** "Diet History": total calories and macros eaten each day, against the plan. */
@Controller
public class DietHistoryController {

    /** Selectable ranges in days; 0 = everything. */
    static final List<Integer> RANGES = List.of(7, 30, 90, 0);

    private final DietService diet;

    public DietHistoryController(DietService diet) {
        this.diet = diet;
    }

    /** One square of the calendar; {@code total} is null when nothing was logged. */
    public record CalendarDay(LocalDate date, DietDayTotal total, boolean inMonth, boolean inRange, boolean today) {}

    /** One month of the calendar, as Monday-to-Sunday weeks. */
    public record CalendarMonth(LocalDate first, List<List<CalendarDay>> weeks) {}

    public record WeekSummary(LocalDate start, int days, int avgCalories, double avgProtein, int percent) {}

    @GetMapping("/diet/history")
    public String history(@RequestParam(defaultValue = "30") int range, Model model) {
        int r = RANGES.contains(range) ? range : 30;
        LocalDate today = LocalDate.now();
        LocalDate from = today.minusDays(r == 0 ? 6 : r - 1);
        if (r == 0) {
            LocalDate first = diet.firstLogDate().orElse(today);
            if (first.isBefore(from)) from = first;
        }
        List<DietDayTotal> days = diet.totalsBetween(from, today);
        DietDay plan = diet.day(today);
        int planned = plan.plannedCalories();

        int logged = days.size();
        double avgKcal = days.stream().mapToInt(DietDayTotal::calories).average().orElse(0);
        double avgProtein = days.stream().mapToDouble(DietDayTotal::protein).average().orElse(0);
        long onPlan = days.stream().filter(d -> Math.abs(d.percentOf(planned) - 100) <= 10).count();

        // Week by week (Monday start), newest first.
        Map<LocalDate, List<DietDayTotal>> byWeek = new TreeMap<>(Comparator.reverseOrder());
        for (DietDayTotal d : days) byWeek.computeIfAbsent(WeightService.weekStart(d.date()), k -> new ArrayList<>()).add(d);
        List<WeekSummary> weeks = new ArrayList<>();
        byWeek.forEach((start, list) -> {
            int avg = (int) Math.round(list.stream().mapToInt(DietDayTotal::calories).average().orElse(0));
            double p = list.stream().mapToDouble(DietDayTotal::protein).average().orElse(0);
            weeks.add(new WeekSummary(start, list.size(), avg, Math.round(p), planned == 0 ? 0 : Math.round(avg * 100f / planned)));
        });

        List<Map<String, Object>> chart = new ArrayList<>();
        Map<LocalDate, DietDayTotal> byDate = new HashMap<>();
        days.forEach(d -> byDate.put(d.date(), d));
        for (LocalDate d = from; !d.isAfter(today); d = d.plusDays(1)) {
            DietDayTotal t = byDate.get(d);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("date", d.toString());
            m.put("kcal", t == null ? null : t.calories());
            if (t != null) {
                m.put("protein", Math.round(t.protein()));
                m.put("carbs", Math.round(t.carbs()));
                m.put("fat", Math.round(t.fat()));
            }
            chart.add(m);
        }

        List<DietDayTotal> newestFirst = new ArrayList<>(days);
        Collections.reverse(newestFirst);
        model.addAttribute("months", calendar(from, today, byDate));
        model.addAttribute("range", r);
        model.addAttribute("ranges", RANGES);
        model.addAttribute("from", from);
        model.addAttribute("spanDays", ChronoUnit.DAYS.between(from, today) + 1);
        model.addAttribute("days", newestFirst);
        model.addAttribute("weeks", weeks);
        model.addAttribute("planned", planned);
        model.addAttribute("plannedProtein", Math.round(plan.plannedProtein()));
        model.addAttribute("logged", logged);
        model.addAttribute("avgKcal", (int) Math.round(avgKcal));
        model.addAttribute("avgProtein", Math.round(avgProtein));
        model.addAttribute("onPlan", onPlan);
        model.addAttribute("chartData", Map.of("days", chart, "planned", planned));
        return "diet/history";
    }

    /** Month grids from {@code from} to {@code today}, newest month first; weeks wholly outside the range are left out. */
    public static List<CalendarMonth> calendar(LocalDate from, LocalDate today, Map<LocalDate, DietDayTotal> byDate) {
        List<CalendarMonth> months = new ArrayList<>();
        for (LocalDate m = today.withDayOfMonth(1); !m.isBefore(from.withDayOfMonth(1)); m = m.minusMonths(1)) {
            LocalDate last = m.withDayOfMonth(m.lengthOfMonth());
            List<List<CalendarDay>> weeks = new ArrayList<>();
            for (LocalDate w = WeightService.weekStart(m); !w.isAfter(last); w = w.plusWeeks(1)) {
                List<CalendarDay> week = new ArrayList<>(7);
                for (int i = 0; i < 7; i++) {
                    LocalDate d = w.plusDays(i);
                    boolean inRange = !d.isBefore(from) && !d.isAfter(today);
                    week.add(new CalendarDay(d, inRange ? byDate.get(d) : null,
                            d.getMonth() == m.getMonth(), inRange, d.equals(today)));
                }
                if (week.stream().anyMatch(CalendarDay::inRange)) weeks.add(week); // skip empty future/past rows
            }
            months.add(new CalendarMonth(m, weeks));
        }
        return months;
    }
}
