package com.gymtracker.service;

import com.gymtracker.entity.DietItemEntity;
import com.gymtracker.entity.DietLogEntity;
import com.gymtracker.model.*;
import com.gymtracker.repository.DietItemRepository;
import com.gymtracker.repository.DietLogRepository;
import com.gymtracker.shared.NotFoundException;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Diet plan CRUD and the daily ticks (tables diet_items, diet_log). */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class DietService {

    private final DietItemRepository items;
    private final DietLogRepository logs;
    private final NutritionService nutrition;

    /**
     * The separate foods of a plan item ("3 eggs (150 g)", "oats 50 g", ...), each with its share of the item's
     * calories and macros so they add up to the item. Items the nutrition table can't split stay one food.
     */
    public List<PlanFood> foods(DietItem item) {
        NutritionService.Estimate estimate = nutrition.estimate(item.food(), item.quantity());
        if (!estimate.complete() || estimate.lines().size() < 2) {
            String base = estimate.complete() ? estimate.lines().get(0).food() : item.food();
            return List.of(new PlanFood(
                    item.id(),
                    0,
                    item.meal(),
                    item.food(),
                    item.quantity(),
                    base,
                    item.calories(),
                    item.protein(),
                    item.carbs(),
                    item.fat()));
        }
        var lines = estimate.lines();
        int foodCount = lines.size();
        int[] calories = shareInt(
                item.calories(),
                lines.stream()
                        .mapToDouble(estimateLine -> estimateLine.calories())
                        .toArray());
        double[] weights = lines.stream()
                .mapToDouble(estimateLine -> estimateLine.calories())
                .toArray();
        double[] protein = share(
                item.protein(),
                lines.stream().mapToDouble(NutritionService.Line::protein).toArray(),
                weights);
        double[] carbs = share(
                item.carbs(),
                lines.stream().mapToDouble(NutritionService.Line::carbs).toArray(),
                weights);
        double[] fat = share(
                item.fat(),
                lines.stream().mapToDouble(NutritionService.Line::fat).toArray(),
                weights);
        List<PlanFood> out = new ArrayList<>();
        for (int foodIndex = 0; foodIndex < foodCount; foodIndex++) {
            var estimateLine = lines.get(foodIndex);
            out.add(new PlanFood(
                    item.id(),
                    foodIndex,
                    item.meal(),
                    estimateLine.food(),
                    capitalise(estimateLine.text()),
                    estimateLine.food(),
                    calories[foodIndex],
                    protein[foodIndex],
                    carbs[foodIndex],
                    fat[foodIndex]));
        }
        return out;
    }

    /** Foods of every plan item, by item id. */
    public Map<Integer, List<PlanFood>> foodsByItem() {
        Map<Integer, List<PlanFood>> out = new LinkedHashMap<>();
        for (DietItem item : plan()) out.put(item.id(), foods(item));
        return out;
    }

    private List<PlanFood> foodsOf(int itemId) {
        DietItem item = plan().stream()
                .filter(candidate -> candidate.id() == itemId)
                .findFirst()
                .orElseThrow(() -> new NotFoundException("No diet item " + itemId));
        return foods(item);
    }

    /** Splits {@code total} by the given parts; the last part takes the rounding so the sum is exact. */
    private static int[] shareInt(int total, double[] parts) {
        double partsTotal = Arrays.stream(parts).sum();
        int[] out = new int[parts.length];
        int assigned = 0;
        for (int partIndex = 0; partIndex < parts.length - 1; partIndex++) {
            out[partIndex] = (int)
                    Math.round(partsTotal > 0 ? total * parts[partIndex] / partsTotal : (double) total / parts.length);
            assigned += out[partIndex];
        }
        out[parts.length - 1] = total - assigned;
        return out;
    }

    private static double[] share(double total, double[] parts, double[] fallbackWeights) {
        double partsTotal = Arrays.stream(parts).sum();
        double[] weights = partsTotal > 0 ? parts : fallbackWeights;
        double weightsTotal = Arrays.stream(weights).sum();
        double[] out = new double[parts.length];
        double assigned = 0;
        for (int partIndex = 0; partIndex < parts.length - 1; partIndex++) {
            out[partIndex] =
                    round1(weightsTotal > 0 ? total * weights[partIndex] / weightsTotal : total / parts.length);
            assigned += out[partIndex];
        }
        out[parts.length - 1] = round1(total - assigned);
        return out;
    }

    private static double round1(double value) {
        return Math.round(value * 10) / 10.0;
    }

    private static String capitalise(String text) {
        return text == null || text.isEmpty() ? "" : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    public List<DietItem> plan() {
        return items.findAllByOrderByPositionAscIdAsc().stream()
                .map(DietItemEntity::toRecord)
                .toList();
    }

    /**
     * Plan items grouped by meal, meals sorted by the time they start ("5:50 – 6:30 am" = 5:50). Meals without a
     * readable time come last, in plan order.
     */
    public Map<String, List<DietItem>> planByMeal() {
        Map<String, List<DietItem>> byMeal =
                plan().stream().collect(Collectors.groupingBy(DietItem::meal, LinkedHashMap::new, Collectors.toList()));
        Map<String, List<DietItem>> sorted = new LinkedHashMap<>();
        byMeal.entrySet().stream()
                .sorted(Comparator.comparingInt(
                        meal -> startMinutes(meal.getValue().get(0).mealTime())))
                .forEach(meal -> sorted.put(meal.getKey(), meal.getValue()));
        return sorted;
    }

    private static final Pattern CLOCK =
            Pattern.compile("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?", Pattern.CASE_INSENSITIVE);

    /**
     * Minutes after midnight a meal time starts at: "5:50 – 6:30 am" = 350, "1:00 – 2:00 pm" = 780, "11:00 – 1:00
     * pm" = 660, "18:30" = 1110. {@link Integer#MAX_VALUE} when there is no time.
     */
    static int startMinutes(String mealTime) {
        if (mealTime == null) return Integer.MAX_VALUE;
        Matcher clock = CLOCK.matcher(mealTime);
        if (!clock.find()) return Integer.MAX_VALUE;
        int hour = Integer.parseInt(clock.group(1));
        int minute = clock.group(2) == null ? 0 : Integer.parseInt(clock.group(2));
        String suffix = clock.group(3);
        if (suffix == null) {
            // "5:50 – 6:30 am": the start borrows the end's am/pm, except "11:00 – 1:00 pm", which starts in the
            // morning
            while (clock.find()) {
                if (clock.group(3) == null) continue;
                suffix = clock.group(3);
                int endHour = Integer.parseInt(clock.group(1));
                if (suffix.equalsIgnoreCase("pm") && hour != 12 && endHour != 12 && hour > endHour) suffix = "am";
            }
        }
        if (suffix != null) hour = hour % 12 + (suffix.equalsIgnoreCase("pm") ? 12 : 0);
        if (hour > 23 || minute > 59) return Integer.MAX_VALUE;
        return hour * 60 + minute;
    }

    public DietDay day(LocalDate date) {
        List<DietItem> plan = plan();
        List<DietLogEntry> eaten = logs.findByLogDateOrderByIdAsc(date).stream()
                .map(DietLogEntity::toRecord)
                .toList();
        Map<String, DietLogEntry> taken = new HashMap<>();
        Map<Integer, Integer> foodCount = new HashMap<>();
        for (DietLogEntry logEntry : eaten) {
            if (logEntry.isExtra()) continue;
            if (logEntry.component() != null) {
                taken.put(logEntry.itemId() + ":" + logEntry.component(), logEntry);
            } else {
                // Logged before foods could be ticked separately: the whole item counts as eaten.
                int itemFoodCount = foodCount.computeIfAbsent(logEntry.itemId(), id -> plan.stream()
                        .filter(planItem -> planItem.id() == id)
                        .findFirst()
                        .map(planItem -> foods(planItem).size())
                        .orElse(1));
                for (int foodIndex = 0; foodIndex < itemFoodCount; foodIndex++)
                    taken.put(logEntry.itemId() + ":" + foodIndex, logEntry);
            }
        }
        List<DietLogEntry> extras = eaten.stream().filter(DietLogEntry::isExtra).toList();
        return new DietDay(
                date,
                taken,
                eaten,
                extras,
                plan.stream().mapToInt(DietItem::calories).sum(),
                plan.stream().mapToDouble(DietItem::protein).sum(),
                plan.stream().mapToDouble(DietItem::carbs).sum(),
                plan.stream().mapToDouble(DietItem::fat).sum());
    }

    /** Ticks or unticks the whole plan item (all its foods). */
    @Transactional
    public DietDay setTaken(LocalDate date, int itemId, boolean taken) {
        return setFoodTaken(date, itemId, null, taken);
    }

    /** Ticks or unticks one food of a plan item ({@code component} null = all of the item's foods). */
    @Transactional
    public DietDay setFoodTaken(LocalDate date, int itemId, Integer component, boolean taken) {
        List<PlanFood> foods = foodsOf(itemId);
        splitWholeItemLog(date, itemId, foods);
        for (PlanFood food : foods) {
            if (component != null && food.index() != component) continue;
            logs.deleteFood(date, itemId, food.index());
            if (taken)
                insertFood(date, food, food.quantity(), food.calories(), food.protein(), food.carbs(), food.fat());
        }
        return day(date);
    }

    /**
     * Records that a plan food was eaten in a different amount today, e.g. "2 eggs" instead of "3 eggs (150 g)".
     * The plan itself is not changed. A blank amount goes back to the planned one.
     */
    @Transactional
    public DietDay changeFood(LocalDate date, int itemId, int component, String quantity) {
        List<PlanFood> foods = foodsOf(itemId);
        PlanFood food = foods.stream()
                .filter(candidate -> candidate.index() == component)
                .findFirst()
                .orElseThrow(() -> new NotFoundException("No such food in the plan"));
        splitWholeItemLog(date, itemId, foods);
        logs.deleteFood(date, itemId, component);
        String eatenQuantity = quantity == null ? "" : quantity.trim();
        if (eatenQuantity.isEmpty() || eatenQuantity.equalsIgnoreCase(food.quantity())) {
            insertFood(date, food, food.quantity(), food.calories(), food.protein(), food.carbs(), food.fat());
        } else {
            NutritionService.Estimate estimate = nutrition.estimate(food.baseFood(), eatenQuantity);
            if (!estimate.complete()) {
                throw new IllegalArgumentException("Couldn't work out \"" + eatenQuantity + "\" for " + food.label()
                        + ". Try an amount like \"100 g\" or \"2\".");
            }
            insertFood(
                    date,
                    food,
                    eatenQuantity,
                    estimate.calories(),
                    estimate.protein(),
                    estimate.carbs(),
                    estimate.fat());
        }
        return day(date);
    }

    /** A whole-item log from before foods were ticked separately becomes one log per food. */
    private void splitWholeItemLog(LocalDate date, int itemId, List<PlanFood> foods) {
        int removed = logs.deleteWholeItem(date, itemId);
        if (removed > 0) {
            for (PlanFood food : foods)
                insertFood(date, food, food.quantity(), food.calories(), food.protein(), food.carbs(), food.fat());
        }
    }

    private void insertFood(
            LocalDate date, PlanFood food, String quantity, int calories, double protein, double carbs, double fat) {
        insertLog(
                date, food.itemId(), food.index(), food.meal(), food.label(), quantity, calories, protein, carbs, fat);
    }

    @Transactional
    public void addExtra(
            LocalDate date,
            String meal,
            String food,
            String quantity,
            int calories,
            double protein,
            double carbs,
            double fat) {
        if (food == null || food.isBlank()) throw new IllegalArgumentException("Food name is required");
        insertLog(
                date,
                null,
                null,
                blankTo(meal, "Extra"),
                food.trim(),
                quantity == null ? "" : quantity.trim(),
                calories,
                protein,
                carbs,
                fat);
    }

    /** A whole plan item (as logged before single foods could be ticked) or an extra. */
    @Transactional
    public void insertLog(
            LocalDate date,
            Integer itemId,
            String meal,
            String food,
            int calories,
            double protein,
            double carbs,
            double fat) {
        insertLog(date, itemId, null, meal, food, "", calories, protein, carbs, fat);
    }

    @Transactional
    public void insertLog(
            LocalDate date,
            Integer itemId,
            Integer component,
            String meal,
            String food,
            String quantity,
            int calories,
            double protein,
            double carbs,
            double fat) {
        logs.save(DietLogEntity.builder()
                .logDate(date)
                .itemId(itemId)
                .component(component)
                .meal(meal)
                .food(food)
                .quantity(quantity == null ? "" : quantity)
                .calories(calories)
                .protein(protein)
                .carbs(carbs)
                .fat(fat)
                .build());
    }

    @Transactional
    public void removeLogEntry(LocalDate date, int logId) {
        logs.deleteEntry(logId, date);
    }

    /** Daily totals of what was eaten between two dates (inclusive); days with nothing logged are left out. */
    public List<DietDayTotal> totalsBetween(LocalDate from, LocalDate to) {
        return logs.totalsBetween(from, to).stream()
                .map(dayTotal -> new DietDayTotal(
                        dayTotal.date(),
                        dayTotal.calories().intValue(),
                        round1(dayTotal.protein()),
                        round1(dayTotal.carbs()),
                        round1(dayTotal.fat()),
                        dayTotal.foods().intValue()))
                .toList();
    }

    /** The first day anything was logged, if any. */
    public Optional<LocalDate> firstLogDate() {
        return logs.findFirstByOrderByLogDateAsc().map(DietLogEntity::getLogDate);
    }

    public Map<LocalDate, Integer> caloriesBetween(LocalDate from, LocalDate to) {
        Map<LocalDate, Integer> out = new TreeMap<>();
        totalsBetween(from, to).forEach(dayTotal -> out.put(dayTotal.date(), dayTotal.calories()));
        return out;
    }

    // ---------- plan CRUD ----------

    @Transactional
    public int addItem(DietItemForm form) {
        DietItemEntity item = fill(
                DietItemEntity.builder()
                        .position(items.maxPosition() + 1)
                        .mealTime(mealTimeOf(form.meal()))
                        .build(),
                form);
        return items.save(item).getId();
    }

    /**
     * Adds what was typed as one plan row per food: "3 eggs, oats 50 g" becomes "Eggs · 3" and "Oats · 50 g". Uses
     * the worked-out numbers of each food. Returns how many rows were added.
     */
    @Transactional
    public int addFoods(DietItemForm form, List<NutritionService.Line> lines) {
        if (lines.size() < 2) {
            addItem(form);
            return 1;
        }
        for (NutritionService.Line line : lines) {
            String[] foodAndAmount = foodAndAmount(line.text(), line.food());
            addItem(new DietItemForm(
                    form.meal(),
                    foodAndAmount[0],
                    foodAndAmount[1],
                    line.calories(),
                    line.protein(),
                    line.carbs(),
                    line.fat(),
                    true,
                    form.mealTime()));
        }
        return lines.size();
    }

    /** Renames a meal and/or changes its time, for all its foods (and food logged in it). */
    @Transactional
    public void renameMeal(String oldMeal, String newMeal, String mealTime) {
        String name = blankTo(newMeal, oldMeal);
        String time = mealTime == null ? "" : mealTime.trim();
        List<DietItemEntity> mealItems = items.findByMeal(oldMeal);
        if (mealItems.isEmpty()) throw new NotFoundException("No meal " + oldMeal);
        for (DietItemEntity item : mealItems) {
            item.setMeal(name);
            item.setMealTime(time);
        }
        if (!name.equals(oldMeal)) logs.renameMeal(oldMeal, name);
    }

    /** The time of a meal already in the plan ("" for a new meal). */
    private String mealTimeOf(String meal) {
        if (meal == null) return "";
        return items.findByMeal(meal.trim()).stream()
                .map(DietItemEntity::getMealTime)
                .filter(time -> time != null && !time.isBlank())
                .findFirst()
                .orElse("");
    }

    /** "3 eggs (150 g)" → {"Eggs", "3 (150 g)"}; the nutrition table's name if no food words are left. */
    static String[] foodAndAmount(String text, String knownName) {
        String amount = NutritionService.amountText(text);
        String words = NutritionService.foodWords(text);
        String food = capitalise(words.isEmpty() ? knownName : words);
        return new String[] {food, amount.isEmpty() && words.isEmpty() ? text.trim() : amount};
    }

    // ---------- moving an older plan to one food per row ----------

    private static final Pattern TIMED_MEAL = Pattern.compile("^(\\d{1,2}:\\d{2})\\s*·\\s*(.+)$");
    private static final Map<String, String[]> KNOWN_MEALS = Map.of(
            "before training", new String[] {"Pre-workout", "5:50 – 6:30 am"},
            "breakfast (post-training)", new String[] {"Post-workout", "7:30 – 8:00 am"},
            "office snack", new String[] {"Office snack", "10:30 – 11:00 am"},
            "lunch", new String[] {"Lunch", "1:00 – 2:00 pm"},
            "snack", new String[] {"Snack", "4:00 – 5:00 pm"},
            "dinner", new String[] {"Dinner", "7:00 – 9:00 pm"});

    /** "07:45 · Breakfast (post-training)" → {"Post-workout", "7:30 – 8:00 am"}; null if the name has no time. */
    static String[] mealAndTime(String meal) {
        Matcher matcher = TIMED_MEAL.matcher(meal == null ? "" : meal.trim());
        if (!matcher.matches()) return null;
        String[] known = KNOWN_MEALS.get(matcher.group(2).trim().toLowerCase(Locale.ROOT));
        return known != null ? known : new String[] {matcher.group(2).trim(), matcher.group(1)};
    }

    /**
     * Plans made before each food had its own row: an item like "Eggs, spinach, oats &amp; whey" becomes one row per
     * food (keeping the item's numbers), and "07:45 · Breakfast" becomes the meal "Post-workout" at "7:30 – 8:00 am".
     * Ticks already logged move to the new rows. Does nothing on a plan that is already like that.
     */
    @Transactional
    public int upgradePlan() {
        int changed = 0;
        Map<String, String> renamed = new LinkedHashMap<>();
        int position = 1;
        for (DietItemEntity item : items.findAllByOrderByPositionAscIdAsc()) {
            String[] mealAndTime = mealAndTime(item.getMeal());
            if (mealAndTime != null) {
                renamed.put(item.getMeal(), mealAndTime[0]);
                item.setMeal(mealAndTime[0]);
                if (item.getMealTime() == null || item.getMealTime().isBlank()) item.setMealTime(mealAndTime[1]);
                changed++;
            }
            List<PlanFood> foods = foods(item.toRecord());
            if (foods.size() < 2) {
                item.setPosition(position++);
                continue;
            }
            List<DietItemEntity> rows = new ArrayList<>();
            for (PlanFood food : foods) {
                String[] foodAndAmount = foodAndAmount(food.quantity(), food.label());
                rows.add(items.save(DietItemEntity.builder()
                        .meal(item.getMeal())
                        .mealTime(item.getMealTime())
                        .food(foodAndAmount[0])
                        .quantity(foodAndAmount[1])
                        .calories(food.calories())
                        .protein(food.protein())
                        .carbs(food.carbs())
                        .fat(food.fat())
                        .position(position++)
                        .build()));
            }
            for (DietLogEntity log : logs.findByItemId(item.getId())) {
                if (log.getComponent() != null && log.getComponent() < rows.size()) {
                    DietItemEntity row = rows.get(log.getComponent());
                    // Eaten as planned stays "as planned" (the amount is now written without the food name).
                    if (log.getQuantity().equals(foods.get(log.getComponent()).quantity()))
                        log.setQuantity(row.getQuantity());
                    log.setItemId(row.getId());
                    log.setComponent(0);
                    log.setFood(row.getFood());
                } else if (log.getComponent() == null) {
                    // Whole item ticked: one log per food.
                    for (int foodIndex = 0; foodIndex < rows.size(); foodIndex++) {
                        DietItemEntity row = rows.get(foodIndex);
                        insertLog(
                                log.getLogDate(),
                                row.getId(),
                                0,
                                row.getMeal(),
                                row.getFood(),
                                row.getQuantity(),
                                row.getCalories(),
                                row.getProtein(),
                                row.getCarbs(),
                                row.getFat());
                    }
                    logs.delete(log);
                } else log.setItemId(null);
            }
            items.delete(item);
            changed++;
        }
        renamed.forEach((oldMeal, newMeal) -> logs.renameMeal(oldMeal, newMeal));
        return changed;
    }

    @Transactional
    public void updateItem(int id, DietItemForm form) {
        fill(items.findById(id).orElseThrow(() -> new NotFoundException("No diet item " + id)), form);
    }

    /** Removes the item from the plan; days it was ticked keep their calories (as off-plan food). */
    @Transactional
    public void deleteItem(int id) {
        logs.detachItem(id);
        items.deleteById(id);
    }

    private static DietItemEntity fill(DietItemEntity item, DietItemForm form) {
        if (form.food() == null || form.food().isBlank()) throw new IllegalArgumentException("Food name is required");
        item.setMeal(blankTo(form.meal(), "Other"));
        if (form.mealTime() != null) item.setMealTime(form.mealTime().trim());
        item.setFood(form.food().trim());
        item.setQuantity(form.quantity() == null ? "" : form.quantity().trim());
        item.setCalories(form.calories() == null ? 0 : form.calories());
        item.setProtein(nz(form.protein()));
        item.setCarbs(nz(form.carbs()));
        item.setFat(nz(form.fat()));
        return item;
    }

    private static double nz(Double value) {
        return value == null ? 0 : value;
    }

    private static String blankTo(String text, String fallback) {
        return text == null || text.isBlank() ? fallback : text.trim();
    }
}
