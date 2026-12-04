package com.gymtracker.web;

import com.gymtracker.model.DietDay;
import com.gymtracker.model.DietItemForm;
import com.gymtracker.service.DietService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.Map;

@Controller
@RequestMapping("/diet")
public class DietController {

    private final DietService service;

    public DietController(DietService service) {
        this.service = service;
    }

    @GetMapping
    public String day(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                      Model model) {
        LocalDate day = date == null ? LocalDate.now() : date;
        model.addAttribute("date", day);
        model.addAttribute("meals", service.planByMeal());
        model.addAttribute("dietDay", service.day(day));
        return "diet/today";
    }

    /** Called by the tick boxes (fetch). Returns the new daily totals. */
    @PostMapping("/toggle")
    @ResponseBody
    public Map<String, Object> toggle(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                      @RequestParam int itemId, @RequestParam boolean taken) {
        DietDay d = service.setTaken(date, itemId, taken);
        return Map.of("consumedCalories", d.consumedCalories(),
                "consumedProtein", Math.round(d.consumedProtein()),
                "consumedCarbs", Math.round(d.consumedCarbs()),
                "consumedFat", Math.round(d.consumedFat()),
                "plannedCalories", d.plannedCalories(),
                "percent", d.percent());
    }

    @PostMapping("/extra")
    public String addExtra(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                           @RequestParam(required = false) String meal, @RequestParam String food,
                           @RequestParam(defaultValue = "0") int calories,
                           @RequestParam(defaultValue = "0") double protein,
                           @RequestParam(defaultValue = "0") double carbs,
                           @RequestParam(defaultValue = "0") double fat, RedirectAttributes ra) {
        service.addExtra(date, meal, food, calories, protein, carbs, fat);
        ra.addFlashAttribute("flash", "Added " + food + " (" + calories + " kcal).");
        return "redirect:/diet?date=" + date;
    }

    @PostMapping("/extra/delete")
    public String deleteExtra(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                              @RequestParam int itemId) {
        service.removeLogEntry(date, itemId);
        return "redirect:/diet?date=" + date;
    }

    @GetMapping("/plan")
    public String plan(Model model) {
        model.addAttribute("meals", service.planByMeal());
        model.addAttribute("dietDay", service.day(LocalDate.now()));
        return "diet/plan";
    }

    @PostMapping("/plan")
    public String addItem(@ModelAttribute DietItemForm form, RedirectAttributes ra) {
        service.addItem(form);
        ra.addFlashAttribute("flash", "Added " + form.food() + " to " + form.meal() + ".");
        return "redirect:/diet/plan";
    }

    @PostMapping("/plan/{id}")
    public String updateItem(@PathVariable int id, @ModelAttribute DietItemForm form, RedirectAttributes ra) {
        service.updateItem(id, form);
        ra.addFlashAttribute("flash", "Saved " + form.food() + ".");
        return "redirect:/diet/plan";
    }

    @PostMapping("/plan/{id}/delete")
    public String deleteItem(@PathVariable int id, RedirectAttributes ra) {
        service.deleteItem(id);
        ra.addFlashAttribute("flash", "Removed the item from the plan.");
        return "redirect:/diet/plan";
    }
}
