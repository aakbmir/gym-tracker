package com.gymtracker.controller;

import com.gymtracker.service.FoodMasterService;
import com.gymtracker.service.NutritionService;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** The food_master list: search it, add foods, and the foods that were not found (excluded_foods). */
@Controller
@RequestMapping("/diet/food-list")
public class FoodController {

    private final FoodMasterService foodMaster;
    private final NutritionService nutrition;

    public FoodController(FoodMasterService foodMaster, NutritionService nutrition) {
        this.foodMaster = foodMaster;
        this.nutrition = nutrition;
    }

    /** Suggestions for the food boxes as you type. */
    @GetMapping("/search")
    @ResponseBody
    public List<Map<String, Object>> search(@RequestParam(required = false) String q) {
        return nutrition.search(q, 12).stream().map(FoodController::json).toList();
    }

    @GetMapping
    public String page(
            @RequestParam(required = false) String q, @RequestParam(required = false) Integer add, Model model) {
        model.addAttribute("q", q == null ? "" : q);
        model.addAttribute("results", q == null || q.isBlank() ? List.of() : nutrition.search(q, 50));
        model.addAttribute("missing", foodMaster.missing());
        model.addAttribute("foodCount", nutrition.foods().size());
        model.addAttribute(
                "categories",
                new TreeSet<>(nutrition.foods().stream()
                        .map(NutritionService.Food::category)
                        .toList()));
        model.addAttribute("addId", add);
        return "diet/foods";
    }

    @PostMapping("/add")
    public String addFood(
            @RequestParam String names,
            @RequestParam(required = false) String category,
            @RequestParam double kcal,
            @RequestParam(required = false) Double protein,
            @RequestParam(required = false) Double carbs,
            @RequestParam(required = false) Double fat,
            @RequestParam(required = false) Double serving,
            @RequestParam(defaultValue = "per100") String per,
            @RequestParam(required = false) Integer missingId,
            RedirectAttributes redirect) {
        try {
            String name = foodMaster.addFood(
                    names, category, kcal, nz(protein), nz(carbs), nz(fat), serving, per.equals("serving"), missingId);
            redirect.addFlashAttribute("flash", "Added " + name + " to the food list.");
            redirect.addAttribute("q", name);
        } catch (IllegalArgumentException error) {
            redirect.addFlashAttribute("flash", error.getMessage());
            if (missingId != null) redirect.addAttribute("add", missingId);
        }
        return "redirect:/diet/food-list";
    }

    @PostMapping("/not-found/{id}/delete")
    public String deleteMissing(@PathVariable int id, RedirectAttributes redirect) {
        foodMaster.deleteMissing(id);
        redirect.addFlashAttribute("flash", "Removed it from the not-found list.");
        return "redirect:/diet/food-list";
    }

    private static Map<String, Object> json(NutritionService.Food food) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("name", food.name());
        out.put("category", food.category());
        out.put("kcal", Math.round(food.kcal()));
        Double serving = food.serving();
        out.put("serving", serving == null ? null : Math.round(serving));
        out.put("servingKcal", serving == null ? null : Math.round(food.kcal() * serving / 100));
        return out;
    }

    private static double nz(Double value) {
        return value == null ? 0 : value;
    }
}
