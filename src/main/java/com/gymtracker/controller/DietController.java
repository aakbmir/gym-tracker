package com.gymtracker.controller;

import com.gymtracker.model.DietDay;
import com.gymtracker.model.DietItem;
import com.gymtracker.model.DietItemForm;
import com.gymtracker.service.DietService;
import com.gymtracker.service.FoodMasterService;
import com.gymtracker.service.NutritionService;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/diet")
public class DietController {

    private final DietService service;
    private final NutritionService nutrition;
    private final FoodMasterService foodMaster;

    public DietController(DietService service, NutritionService nutrition, FoodMasterService foodMaster) {
        this.service = service;
        this.nutrition = nutrition;
        this.foodMaster = foodMaster;
    }

    /** Live calorie preview for the forms (food + quantity → kcal and macros). */
    @GetMapping("/calories")
    @ResponseBody
    public Map<String, Object> estimate(
            @RequestParam(required = false) String food, @RequestParam(required = false) String quantity) {
        NutritionService.Estimate estimate = nutrition.estimate(food, quantity);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("calories", estimate.calories());
        out.put("protein", estimate.protein());
        out.put("carbs", estimate.carbs());
        out.put("fat", estimate.fat());
        out.put("complete", estimate.complete());
        out.put(
                "lines",
                estimate.lines().stream()
                        .map(line -> Map.of(
                                "text",
                                line.text(),
                                "food",
                                line.food(),
                                "grams",
                                line.grams(),
                                "calories",
                                line.calories()))
                        .toList());
        out.put("unknown", estimate.unknown());
        return out;
    }

    /** Fills in calories and macros from food + quantity; null (with a message) if part of it is unknown. */
    private DietItemForm calculated(DietItemForm form, RedirectAttributes redirect) {
        NutritionService.Estimate estimate = nutrition.estimate(form.food(), form.quantity());
        // Foods that are not in food_master are noted in excluded_foods (Diet & Weight → Food List) to look up later.
        if (!estimate.unknown().isEmpty()) foodMaster.recordMissing(estimate.unknown());
        else if (estimate.lines().isEmpty()
                && form.food() != null
                && !form.food().isBlank()) foodMaster.recordMissing(List.of(form.food()));
        if (form.isManual()) return form;
        if (!estimate.complete()) {
            redirect.addFlashAttribute(
                    "flash",
                    "Couldn't work out the calories for: "
                            + String.join(
                                    ", ",
                                    estimate.unknown().isEmpty()
                                            ? List.of(String.valueOf(form.food()))
                                            : estimate.unknown())
                            + ". Write it with an amount like \"200 g\" or \"2 eggs\", or tick \"Enter calories myself\"."
                            + " It is noted under Diet & Weight → Food List so you can add it later.");
            return null;
        }
        return form.withNutrition(estimate.calories(), estimate.protein(), estimate.carbs(), estimate.fat());
    }

    @GetMapping("/today")
    public String day(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            Model model) {
        LocalDate day = date == null ? LocalDate.now() : date;
        model.addAttribute("date", day);
        model.addAttribute("meals", service.planByMeal());
        model.addAttribute("foods", service.foodsByItem());
        model.addAttribute("dietDay", service.day(day));
        return "diet/today";
    }

    /** Called by the tick boxes (fetch). Returns the new daily totals. */
    @PostMapping("/today/tick")
    @ResponseBody
    public Map<String, Object> toggle(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam int itemId,
            @RequestParam(required = false) Integer component,
            @RequestParam boolean taken) {
        DietDay dietDay = service.setFoodTaken(date, itemId, component, taken);
        return Map.of(
                "consumedCalories",
                dietDay.consumedCalories(),
                "consumedProtein",
                Math.round(dietDay.consumedProtein()),
                "consumedCarbs",
                Math.round(dietDay.consumedCarbs()),
                "consumedFat",
                Math.round(dietDay.consumedFat()),
                "plannedCalories",
                dietDay.plannedCalories(),
                "percent",
                dietDay.percent());
    }

    /** Diet Today: eat a different amount of a plan food than planned (the plan itself stays as it is). */
    @PostMapping("/today/change-amount")
    public String changeFood(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam int itemId,
            @RequestParam int component,
            @RequestParam(required = false) String quantity,
            RedirectAttributes redirect) {
        try {
            service.changeFood(date, itemId, component, quantity);
            redirect.addFlashAttribute(
                    "flash",
                    quantity == null || quantity.isBlank()
                            ? "Back to the planned amount."
                            : "Changed to " + quantity.trim() + " for this day.");
        } catch (IllegalArgumentException error) {
            redirect.addFlashAttribute("flash", error.getMessage());
        }
        return "redirect:/diet/today?date=" + date;
    }

    @PostMapping("/today/add-food")
    public String addExtra(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String meal,
            @RequestParam String food,
            @RequestParam(required = false) String quantity,
            @RequestParam(required = false) Integer calories,
            @RequestParam(required = false) Double protein,
            @RequestParam(required = false) Double carbs,
            @RequestParam(required = false) Double fat,
            @RequestParam(required = false) Boolean manual,
            RedirectAttributes redirect) {
        DietItemForm form = calculated(
                new DietItemForm(meal, food, quantity, calories, protein, carbs, fat, manual, null), redirect);
        if (form == null) return "redirect:/diet/today?date=" + date;
        String label =
                quantity == null || quantity.isBlank() ? food.trim() : food.trim() + " (" + quantity.trim() + ")";
        int kcal = form.calories() == null ? 0 : form.calories();
        service.addExtra(date, meal, food, quantity, kcal, nz(form.protein()), nz(form.carbs()), nz(form.fat()));
        redirect.addFlashAttribute("flash", "Added " + label + " — " + kcal + " kcal.");
        return "redirect:/diet/today?date=" + date;
    }

    @PostMapping("/today/remove-food")
    public String deleteExtra(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, @RequestParam int id) {
        service.removeLogEntry(date, id);
        return "redirect:/diet/today?date=" + date;
    }

    @GetMapping("/plan")
    public String plan(Model model) {
        model.addAttribute("meals", service.planByMeal());
        model.addAttribute("dietDay", service.day(LocalDate.now()));
        return "diet/plan";
    }

    /** Adds food to a meal of the plan; "3 eggs, oats 50 g" becomes one row per food. */
    @PostMapping("/plan/add-food")
    public String addItem(@ModelAttribute DietItemForm form, RedirectAttributes redirect) {
        DietItemForm calculatedForm = calculated(form, redirect);
        if (calculatedForm == null) return "redirect:/diet/plan";
        List<NutritionService.Line> lines = calculatedForm.isManual()
                ? List.of()
                : nutrition.estimate(form.food(), form.quantity()).lines();
        int rows = service.addFoods(calculatedForm, lines);
        redirect.addFlashAttribute(
                "flash",
                "Added " + (rows > 1 ? rows + " foods" : calculatedForm.food()) + " to " + calculatedForm.meal() + " — "
                        + calculatedForm.calories() + " kcal.");
        return "redirect:/diet/plan";
    }

    /** Renames a meal and/or changes its time. */
    @PostMapping("/plan/edit-meal")
    public String renameMeal(
            @RequestParam String oldMeal,
            @RequestParam String meal,
            @RequestParam(required = false) String mealTime,
            RedirectAttributes redirect) {
        service.renameMeal(oldMeal, meal, mealTime);
        redirect.addFlashAttribute("flash", "Saved the meal " + meal.trim() + ".");
        return "redirect:/diet/plan";
    }

    @PostMapping("/plan/{id}/edit")
    public String updateItem(@PathVariable int id, @ModelAttribute DietItemForm form, RedirectAttributes redirect) {
        DietItem old = service.plan().stream()
                .filter(item -> item.id() == id)
                .findFirst()
                .orElse(null);
        DietItemForm calculatedForm;
        if (!form.isManual()
                && old != null
                && Objects.equals(trim(old.food()), trim(form.food()))
                && Objects.equals(trim(old.quantity()), trim(form.quantity()))) {
            // Only the meal changed: keep the numbers as they are.
            calculatedForm = form.withNutrition(old.calories(), old.protein(), old.carbs(), old.fat());
        } else {
            calculatedForm = calculated(form, redirect);
            if (calculatedForm == null) return "redirect:/diet/plan";
        }
        service.updateItem(id, calculatedForm);
        redirect.addFlashAttribute(
                "flash", "Saved " + calculatedForm.food() + " — " + calculatedForm.calories() + " kcal.");
        return "redirect:/diet/plan";
    }

    @PostMapping("/plan/{id}/delete")
    public String deleteItem(@PathVariable int id, RedirectAttributes redirect) {
        service.deleteItem(id);
        redirect.addFlashAttribute("flash", "Removed the item from the plan.");
        return "redirect:/diet/plan";
    }

    private static String trim(String text) {
        return text == null ? "" : text.trim();
    }

    private static double nz(Double value) {
        return value == null ? 0 : value;
    }
}
