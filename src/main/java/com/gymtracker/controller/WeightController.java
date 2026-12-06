package com.gymtracker.controller;

import com.gymtracker.model.WeightGoals;
import com.gymtracker.model.WeightReport;
import com.gymtracker.service.DietService;
import com.gymtracker.service.WeightService;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/body-weight")
public class WeightController {

    private final WeightService weights;
    private final DietService diet;

    public WeightController(WeightService weights, DietService diet) {
        this.weights = weights;
        this.diet = diet;
    }

    @GetMapping
    public String page(Model model) {
        WeightReport report = weights.report(diet.day(LocalDate.now()).plannedCalories());
        model.addAttribute("report", report);
        model.addAttribute("chartData", chartData(report));
        model.addAttribute(
                "lastWeight",
                report.points().isEmpty()
                        ? null
                        : report.points().get(report.points().size() - 1).weight());
        List<WeightReport.Point> newestFirst = new ArrayList<>(report.points());
        java.util.Collections.reverse(newestFirst);
        model.addAttribute("rows", newestFirst);
        return "weight";
    }

    @PostMapping("/add")
    public String log(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam double weight,
            @RequestParam(required = false) String notes,
            RedirectAttributes redirect) {
        boolean replaced = weights.log(date, weight, notes);
        redirect.addFlashAttribute(
                "flash",
                "Logged " + weight + " kg for " + date + "."
                        + (replaced ? " It replaced the earlier weigh-in of that week." : ""));
        return "redirect:/body-weight";
    }

    @PostMapping("/delete")
    public String delete(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, RedirectAttributes redirect) {
        weights.delete(date);
        redirect.addFlashAttribute("flash", "Deleted the weigh-in of " + date + ".");
        return "redirect:/body-weight";
    }

    /** Plain maps so the chart script gets ISO date strings. */
    private static Map<String, Object> chartData(WeightReport report) {
        List<Map<String, Object>> points = new ArrayList<>();
        for (var point : report.points()) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("date", point.date().toString());
            entry.put("weight", point.weight());
            entry.put("change", point.change());
            points.add(entry);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("points", points);
        out.put("start", report.startWeight());
        out.put("rateLow", WeightGoals.RATE_LOW);
        out.put("rateHigh", WeightGoals.RATE_HIGH);
        return out;
    }
}
