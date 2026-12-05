package com.gymtracker.web;

import com.gymtracker.model.DietDay;
import com.gymtracker.model.DietItemForm;
import com.gymtracker.model.DietItem;
import com.gymtracker.service.DietService;
import com.gymtracker.service.NutritionService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Controller
@RequestMapping("/diet")
public class DietController {

    private final DietService service;
    private final NutritionService nutrition;

    public DietController(DietService service, NutritionService nutrition) {
        this.service = service;
        this.nutrition = nutrition;
    }

    /** Live calorie preview for the forms (food + quantity → kcal and macros). */
    @GetMapping("/estimate")
    @ResponseBody
    public Map<String, Object> estimate(@RequestParam(required = false) String food,
                                        @RequestParam(required = false) String quantity) {
        NutritionService.Estimate e = nutrition.estimate(food, quantity);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("calories", e.calories());
        out.put("protein", e.protein());
        out.put("carbs", e.carbs());
        out.put("fat", e.fat());
        out.put("complete", e.complete());
        out.put("lines", e.lines().stream().map(l -> Map.of("text", l.text(), "food", l.food(),
                "grams", l.grams(), "calories", l.calories())).toList());
        out.put("unknown", e.unknown());
        return out;
    }

    /** Fills in calories and macros from food + quantity; null (with a message) if part of it is unknown. */
    private DietItemForm calculated(DietItemForm form, RedirectAttributes ra) {
        if (form.isManual()) return form;
        NutritionService.Estimate e = nutrition.estimate(form.food(), form.quantity());
        if (!e.complete()) {
            ra.addFlashAttribute("flash", "Couldn't work out the calories for: " + String.join(", ",
                    e.unknown().isEmpty() ? List.of(String.valueOf(form.food())) : e.unknown())
                    + ". Write it with an amount like \"200 g\" or \"2 eggs\", or tick \"Enter calories myself\".");
            return null;
        }
        return form.withNutrition(e.calories(), e.protein(), e.carbs(), e.fat());
    }

    @GetMapping
    public String day(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                      Model model) {
        LocalDate day = date == null ? LocalDate.now() : date;
        model.addAttribute("date", day);
        model.addAttribute("meals", service.planByMeal());
        model.addAttribute("foods", service.foodsByItem());
        model.addAttribute("dietDay", service.day(day));
        return "diet/today";
    }

    /** Called by the tick boxes (fetch). Returns the new daily totals. */
    @PostMapping("/toggle")
    @ResponseBody
    public Map<String, Object> toggle(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                      @RequestParam int itemId, @RequestParam(required = false) Integer component,
                                      @RequestParam boolean taken) {
        DietDay d = service.setFoodTaken(date, itemId, component, taken);
        return Map.of("consumedCalories", d.consumedCalories(),
                "consumedProtein", Math.round(d.consumedProtein()),
                "consumedCarbs", Math.round(d.consumedCarbs()),
                "consumedFat", Math.round(d.consumedFat()),
                "plannedCalories", d.plannedCalories(),
                "percent", d.percent());
    }

    /** Diet Today: eat a different amount of a plan food than planned (the plan itself stays as it is). */
    @PostMapping("/food")
    public String changeFood(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                             @RequestParam int itemId, @RequestParam int component,
                             @RequestParam(required = false) String quantity, RedirectAttributes ra) {
        try {
            service.changeFood(date, itemId, component, quantity);
            ra.addFlashAttribute("flash", quantity == null || quantity.isBlank()
                    ? "Back to the planned amount." : "Changed to " + quantity.trim() + " for this day.");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("flash", e.getMessage());
        }
        return "redirect:/diet?date=" + date;
    }

    @PostMapping("/extra")
    public String addExtra(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                           @RequestParam(required = false) String meal, @RequestParam String food,
                           @RequestParam(required = false) String quantity,
                           @RequestParam(required = false) Integer calories,
                           @RequestParam(required = false) Double protein,
                           @RequestParam(required = false) Double carbs,
                           @RequestParam(required = false) Double fat,
                           @RequestParam(required = false) Boolean manual, RedirectAttributes ra) {
        DietItemForm form = calculated(new DietItemForm(meal, food, quantity, calories, protein, carbs, fat, manual), ra);
        if (form == null) return "redirect:/diet?date=" + date;
        String label = quantity == null || quantity.isBlank() ? food.trim() : food.trim() + " (" + quantity.trim() + ")";
        int kcal = form.calories() == null ? 0 : form.calories();
        service.addExtra(date, meal, food, quantity, kcal, nz(form.protein()), nz(form.carbs()), nz(form.fat()));
        ra.addFlashAttribute("flash", "Added " + label + " — " + kcal + " kcal.");
        return "redirect:/diet?date=" + date;
    }

    @PostMapping("/extra/delete")
    public String deleteExtra(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                              @RequestParam int id) {
        service.removeLogEntry(date, id);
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
        DietItemForm f = calculated(form, ra);
        if (f == null) return "redirect:/diet/plan";
        service.addItem(f);
        ra.addFlashAttribute("flash", "Added " + f.food() + " to " + f.meal() + " — " + f.calories() + " kcal.");
        return "redirect:/diet/plan";
    }

    @PostMapping("/plan/{id}")
    public String updateItem(@PathVariable int id, @ModelAttribute DietItemForm form, RedirectAttributes ra) {
        DietItem old = service.plan().stream().filter(i -> i.id() == id).findFirst().orElse(null);
        DietItemForm f;
        if (!form.isManual() && old != null && Objects.equals(trim(old.food()), trim(form.food()))
                && Objects.equals(trim(old.quantity()), trim(form.quantity()))) {
            // Only the meal changed: keep the numbers as they are.
            f = form.withNutrition(old.calories(), old.protein(), old.carbs(), old.fat());
        } else {
            f = calculated(form, ra);
            if (f == null) return "redirect:/diet/plan";
        }
        service.updateItem(id, f);
        ra.addFlashAttribute("flash", "Saved " + f.food() + " — " + f.calories() + " kcal.");
        return "redirect:/diet/plan";
    }

    @PostMapping("/plan/{id}/delete")
    public String deleteItem(@PathVariable int id, RedirectAttributes ra) {
        service.deleteItem(id);
        ra.addFlashAttribute("flash", "Removed the item from the plan.");
        return "redirect:/diet/plan";
    }

    private static String trim(String s) { return s == null ? "" : s.trim(); }

    private static double nz(Double d) { return d == null ? 0 : d; }
}
