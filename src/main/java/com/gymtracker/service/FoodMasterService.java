package com.gymtracker.service;

import com.gymtracker.entity.ExcludedFoodEntity;
import com.gymtracker.entity.FoodMasterEntity;
import com.gymtracker.repository.ExcludedFoodRepository;
import com.gymtracker.repository.FoodMasterRepository;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The food_master table (the foods the calorie calculator knows) and the excluded_foods table (foods that were eaten but
 * not found, to be looked up later).
 * <p>
 * At startup every food of {@code nutrition/foods.csv} whose key is not in food_master yet is added; rows already there
 * are left as they are, so values changed in the database are kept. The calculator then uses the table.
 */
@Service
public class FoodMasterService {

    private static final Logger log = LoggerFactory.getLogger(FoodMasterService.class);

    private final FoodMasterRepository foods;
    private final ExcludedFoodRepository excluded;
    private final NutritionService nutrition;
    private final JdbcTemplate jdbc;

    public FoodMasterService(
            FoodMasterRepository foods,
            ExcludedFoodRepository excluded,
            NutritionService nutrition,
            JdbcTemplate jdbc) {
        this.foods = foods;
        this.excluded = excluded;
        this.nutrition = nutrition;
        this.jdbc = jdbc;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void seedAndLoad() {
        Set<String> existing = new HashSet<>(foods.findAllKeys());
        List<NutritionService.Food> missing = NutritionService.readCsv().stream()
                .filter(food -> !existing.contains(food.key()))
                .toList();
        if (!missing.isEmpty()) {
            LocalDateTime now = LocalDateTime.now();
            jdbc.batchUpdate(
                    "insert into food_master (food_key, name, aliases, category, kcal, protein, carbs, fat, units,"
                            + " cooked_key, source, created_at) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'seed', ?)"
                            + " on conflict (food_key) do nothing",
                    missing,
                    500,
                    (statement, food) -> {
                        statement.setString(1, food.key());
                        statement.setString(2, food.name());
                        statement.setString(3, String.join("|", food.aliases()));
                        statement.setString(4, food.category());
                        statement.setDouble(5, food.kcal());
                        statement.setDouble(6, food.protein());
                        statement.setDouble(7, food.carbs());
                        statement.setDouble(8, food.fat());
                        statement.setString(9, food.unitsText());
                        statement.setString(10, food.cookedKey());
                        statement.setObject(11, now);
                    });
            log.info("Added {} foods from foods.csv to food_master", missing.size());
        }
        reload();
    }

    /** Points the calculator at the current rows of food_master. */
    public void reload() {
        List<NutritionService.Food> all =
                foods.findAll().stream().map(FoodMasterService::toFood).toList();
        if (!all.isEmpty()) nutrition.use(all);
        log.info("Calorie calculator uses {} foods from food_master", all.size());
    }

    private static NutritionService.Food toFood(FoodMasterEntity row) {
        return NutritionService.food(
                row.getFoodKey(),
                row.getAliases(),
                row.getKcal(),
                row.getProtein(),
                row.getCarbs(),
                row.getFat(),
                row.getUnits(),
                row.getCookedKey(),
                row.getCategory());
    }

    public long count() {
        return foods.count();
    }

    /** Remembers the parts of a meal that could not be worked out, so they can be looked up later. */
    @Transactional
    public void recordMissing(Collection<String> unknownParts) {
        LocalDateTime now = LocalDateTime.now();
        for (String part : unknownParts) {
            String name = NutritionService.foodWords(part);
            if (name.isEmpty() || name.length() > 200) continue;
            ExcludedFoodEntity row = excluded.findByName(name).orElse(null);
            if (row == null)
                row = ExcludedFoodEntity.builder()
                        .name(name)
                        .firstSeen(now)
                        .timesSearched(0)
                        .build();
            row.setTimesSearched(row.getTimesSearched() + 1);
            row.setLastSeen(now);
            row.setLastText(part.trim().length() > 500 ? part.trim().substring(0, 500) : part.trim());
            excluded.save(row);
        }
    }

    public List<ExcludedFoodEntity> missing() {
        return excluded.findAllByOrderByLastSeenDesc();
    }

    @Transactional
    public void deleteMissing(int id) {
        excluded.deleteById(id);
    }

    /**
     * Adds a food to food_master (values per 100 g, or per serving when {@code perServing}) and takes it off the
     * missing list. Returns the new food's display name.
     */
    @Transactional
    public String addFood(
            String names,
            String category,
            double kcal,
            double protein,
            double carbs,
            double fat,
            Double servingGrams,
            boolean perServing,
            Integer missingId) {
        List<String> aliases = Arrays.stream(names.split("[|,]"))
                .map(String::trim)
                .filter(alias -> !alias.isEmpty())
                .map(alias -> alias.toLowerCase(Locale.ROOT))
                .distinct()
                .toList();
        if (aliases.isEmpty()) throw new IllegalArgumentException("Give the food a name.");
        if (perServing && (servingGrams == null || servingGrams <= 0))
            throw new IllegalArgumentException("Give the grams of one serving to enter values per serving.");
        double factor = perServing ? 100.0 / servingGrams : 1;
        String key = uniqueKey(aliases.get(0));
        String units = servingGrams == null || servingGrams <= 0
                ? ""
                : "piece=" + (servingGrams % 1 == 0 ? String.valueOf(servingGrams.longValue()) : servingGrams);
        foods.save(FoodMasterEntity.builder()
                .foodKey(key)
                .name(capitalise(aliases.get(0)))
                .aliases(String.join("|", aliases))
                .category(category == null || category.isBlank() ? "My foods" : category.trim())
                .kcal(round1(kcal * factor))
                .protein(round1(protein * factor))
                .carbs(round1(carbs * factor))
                .fat(round1(fat * factor))
                .units(units)
                .source("user")
                .createdAt(LocalDateTime.now())
                .build());
        if (missingId != null) excluded.deleteById(missingId);
        // Anything else on the missing list that this food now covers goes too.
        Set<String> covered = aliases.stream().map(NutritionService::normalise).collect(Collectors.toSet());
        foods.flush();
        reload();
        for (ExcludedFoodEntity row : excluded.findAll())
            if (covered.contains(NutritionService.normalise(row.getName()))) excluded.delete(row);
        return capitalise(aliases.get(0));
    }

    private String uniqueKey(String name) {
        String base = NutritionService.normalise(name).replace(' ', '_');
        if (base.isEmpty()) base = "food";
        String key = base;
        for (int suffix = 2; foods.findByFoodKey(key).isPresent(); suffix++) key = base + "_" + suffix;
        return key;
    }

    private static double round1(double value) {
        return Math.round(value * 10) / 10.0;
    }

    private static String capitalise(String text) {
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
