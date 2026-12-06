package com.gymtracker.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

/**
 * Works out calories and macros from a food name and a free-text quantity, using the built-in table in
 * {@code nutrition/foods.csv} (values per 100 g, raw/dry unless the food is "cooked").
 * <p>
 * Understands lists like "Chicken breast 170 g (air-fried), basmati rice 100 g, carrot 75 g",
 * counts ("3 eggs", "1 banana"), grams in brackets ("3 eggs (150 g)"), kg / ml / l, and household
 * units (scoop, slice, tbsp, tsp, cup). If the quantity names no food ("200 g"), the food name is used.
 */
@Service
public class NutritionService {

    /** One food of the table. {@code units} maps piece/slice/scoop/tbsp/tsp/cup to grams. */
    public record Food(
            String key,
            String name,
            double kcal,
            double protein,
            double carbs,
            double fat,
            Map<String, Double> units,
            String cookedKey) {}

    /** One recognised part of the quantity. */
    public record Line(
            String text, String food, double grams, int calories, double protein, double carbs, double fat) {}

    /** The total, what was recognised, and the parts that could not be worked out. */
    public record Estimate(
            int calories, double protein, double carbs, double fat, List<Line> lines, List<String> unknown) {
        public boolean complete() {
            return unknown.isEmpty() && !lines.isEmpty();
        }
    }

    private static final Pattern BRACKET_GRAMS =
            Pattern.compile("\\((?:[^)]*?)(\\d+(?:\\.\\d+)?)\\s*(g|gm|gms|grams?|ml)\\b[^)]*\\)");
    private static final Pattern BRACKETS = Pattern.compile("\\([^)]*\\)");
    private static final Pattern AMOUNT = Pattern.compile(
            "(\\d+(?:\\.\\d+)?(?:/\\d+)?|½|¼|¾|half|one|two|three|four|five|six|a|an)\\s*"
                    + "(kg|kgs|g|gm|gms|grams?|ml|millilit(?:re|er)s?|l|lit(?:re|er)s?|scoops?|slices?|tbsps?|tablespoons?|tsps?|teaspoons?|cups?|pcs?|pieces?|servings?|plates?|bowls?|portions?|x)?(?![a-z])");
    private static final Set<String> COOKED_WORDS =
            Set.of("cooked", "boiled", "steamed", "grilled", "roasted", "baked");
    private static final Map<String, Double> WORD_NUMBERS = Map.of(
            "½", 0.5, "¼", 0.25, "¾", 0.75, "half", 0.5, "one", 1.0, "two", 2.0, "three", 3.0, "four", 4.0, "five", 5.0,
            "six", 6.0);

    private final Map<String, Food> byKey = new LinkedHashMap<>();
    /** Normalised name → food, longest names first so "peanut butter" wins over "butter". */
    private final List<Map.Entry<String, Food>> names = new ArrayList<>();

    public NutritionService() {
        load();
    }

    public Collection<Food> foods() {
        return byKey.values();
    }

    public Estimate estimate(String food, String quantity) {
        String trimmedQuantity = quantity == null ? "" : quantity.trim();
        String trimmedFood = food == null ? "" : food.trim();
        List<String> parts = split(trimmedQuantity.isEmpty() ? trimmedFood : trimmedQuantity);
        List<Line> lines = new ArrayList<>();
        List<String> unknown = new ArrayList<>();
        for (String part : parts) {
            if (part.isBlank()) continue;
            // "cheeseburger and fries" is two foods, "mac and cheese" is one: split on "and" only if every piece is
            // known.
            List<Line> pieces = splitOnAnd(part, trimmedFood);
            if (pieces != null) {
                lines.addAll(pieces);
                continue;
            }
            boolean amountOnly = isAmountOnly(part);
            Line line = line(part, null);
            // Just an amount ("200 g", "3"): the food name says what it is ("Oats" + "60 g, milk 200 ml").
            if (line == null && amountOnly && !trimmedFood.isEmpty()) line = line(part, trimmedFood);
            if (line == null)
                unknown.add(amountOnly && !trimmedFood.isEmpty() ? trimmedFood + " " + part.trim() : part.trim());
            else lines.add(line);
        }
        double totalProtein = 0, totalCarbs = 0, totalFat = 0;
        int totalCalories = 0;
        for (Line parsedLine : lines) {
            totalCalories += parsedLine.calories();
            totalProtein += parsedLine.protein();
            totalCarbs += parsedLine.carbs();
            totalFat += parsedLine.fat();
        }
        return new Estimate(totalCalories, round1(totalProtein), round1(totalCarbs), round1(totalFat), lines, unknown);
    }

    /** True for "200 g", "3", "2 slices", "1 scoop (30 g)": an amount with no food words. */
    private static boolean isAmountOnly(String part) {
        String remainder = BRACKETS.matcher(part.toLowerCase(Locale.ROOT)).replaceAll(" ");
        remainder = AMOUNT.matcher(remainder)
                .replaceAll(" ")
                .replaceAll(
                        "\\b(cooked|boiled|steamed|grilled|roasted|baked|raw|dry|uncooked|fried|air fried|of|approx|about)\\b",
                        " ");
        return remainder.replaceAll("[^a-z]", "").isEmpty()
                && part.matches(".*\\d.*|.*\\b(half|one|two|three|four|five|six)\\b.*");
    }

    /** Works out one part such as "oats 50 g in water"; null if the food or the amount is unknown. */
    private Line line(String part, String foodName) {
        String lower = part.toLowerCase(Locale.ROOT);
        Double bracketGrams = null;
        Matcher bracketMatcher = BRACKET_GRAMS.matcher(lower);
        if (bracketMatcher.find()) bracketGrams = Double.parseDouble(bracketMatcher.group(1));
        String text = BRACKETS.matcher(lower).replaceAll(" ");

        String nameText = normalise(foodName == null ? text : foodName.toLowerCase(Locale.ROOT));
        List<int[]> hits = findFoods(nameText);
        if (hits.isEmpty()) return null;

        // Amounts in the text, ignoring words that are part of a food name ("a" in "banana" never matches: whole words
        // only).
        List<Amount> amounts = amounts(text);
        Amount amount = amounts.stream()
                .filter(candidate -> candidate.massUnit())
                .findFirst()
                .orElse(amounts.isEmpty() ? null : amounts.get(0));

        // Several foods in one part ("water with 5 g creatine"): take the one nearest to the amount.
        int[] hit = hits.get(0);
        if (hits.size() > 1 && amount != null && foodName == null) {
            int amountPosition = positionInNormalised(text, amount.start());
            hit = hits.stream()
                    .min(Comparator.comparingInt(foodHit ->
                            Math.min(Math.abs(foodHit[0] - amountPosition), Math.abs(foodHit[1] - amountPosition))))
                    .orElse(hit);
        }
        Food food = names.get(hit[2]).getValue();
        boolean cooked = Arrays.stream(normalise(lower).split(" ")).anyMatch(COOKED_WORDS::contains);
        if (cooked && food.cookedKey() != null && byKey.containsKey(food.cookedKey()))
            food = byKey.get(food.cookedKey());

        Double grams = bracketGrams != null
                ? bracketGrams
                : amount == null ? food.units().get("piece") : amount.grams(food);
        if (grams == null) return null;
        double factor = grams / 100.0;
        return new Line(
                part.trim(),
                food.name(),
                round1(grams),
                (int) Math.round(food.kcal() * factor),
                round1(food.protein() * factor),
                round1(food.carbs() * factor),
                round1(food.fat() * factor));
    }

    private record Amount(double value, String unit, int start) {
        boolean massUnit() {
            return unit != null
                    && (unit.startsWith("k") || unit.startsWith("g") || unit.startsWith("m") || unit.startsWith("l"));
        }

        Double grams(Food food) {
            if (unit == null
                    || unit.startsWith("p")
                    || unit.startsWith("serv")
                    || unit.startsWith("bowl")
                    || unit.equals("x")) {
                Double piece = food.units().get("piece");
                return piece == null ? null : value * piece;
            }
            if (unit.startsWith("kg")) return value * 1000;
            if (unit.startsWith("g")) return value;
            if (unit.startsWith("m")) return value; // ml ≈ g
            if (unit.startsWith("l")) return value * 1000;
            if (unit.startsWith("scoop")) return value * food.units().getOrDefault("scoop", 30.0);
            if (unit.startsWith("slice"))
                return value * food.units().getOrDefault("slice", food.units().getOrDefault("piece", 30.0));
            if (unit.startsWith("tb") || unit.startsWith("table"))
                return value * food.units().getOrDefault("tbsp", 15.0);
            if (unit.startsWith("ts") || unit.startsWith("tea"))
                return value * food.units().getOrDefault("tsp", 5.0);
            if (unit.startsWith("cup")) return value * food.units().getOrDefault("cup", 240.0);
            return null;
        }
    }

    private static List<Amount> amounts(String text) {
        List<Amount> out = new ArrayList<>();
        Matcher matcher = AMOUNT.matcher(text);
        while (matcher.find()) {
            if (matcher.start() > 0 && Character.isLetter(text.charAt(matcher.start() - 1))) continue;
            String number = matcher.group(1);
            boolean wordNumber = !Character.isDigit(number.charAt(0));
            if ((number.equals("a") || number.equals("an")) && matcher.group(2) == null)
                continue; // "a" alone is not "1"
            double value;
            if (number.equals("a") || number.equals("an")) value = 1;
            else if (wordNumber) value = WORD_NUMBERS.getOrDefault(number, 1.0);
            else if (number.contains("/")) {
                String[] fraction = number.split("/");
                value = Double.parseDouble(fraction[0]) / Double.parseDouble(fraction[1]);
            } else value = Double.parseDouble(number);
            out.add(new Amount(value, matcher.group(2), matcher.start()));
        }
        return out;
    }

    /** Matches food names as whole words; returns [start, end, index into names] without overlaps. */
    private List<int[]> findFoods(String normalised) {
        String padded = " " + normalised + " ";
        List<int[]> hits = new ArrayList<>();
        boolean[] used = new boolean[padded.length()];
        for (int nameIndex = 0; nameIndex < names.size(); nameIndex++) {
            String paddedName = " " + names.get(nameIndex).getKey() + " ";
            int from = 0, foundAt;
            while ((foundAt = padded.indexOf(paddedName, from)) >= 0) {
                int start = foundAt + 1, end = foundAt + paddedName.length() - 1;
                boolean free = true;
                for (int position = start; position < end; position++)
                    if (used[position]) {
                        free = false;
                        break;
                    }
                if (free) {
                    for (int position = start; position < end; position++) used[position] = true;
                    hits.add(new int[] {start - 1, end - 1, nameIndex});
                }
                from = foundAt + 1;
            }
        }
        hits.sort(Comparator.comparingInt(foodHit -> foodHit[0]));
        return hits;
    }

    /** Approximate position of a raw-text index within its normalised form (same word count before it). */
    private static int positionInNormalised(String raw, int rawIndex) {
        return normalise(raw.substring(0, Math.min(rawIndex, raw.length()))).length() + 1;
    }

    /** Lower case, letters only, single spaces, words singular ("berries" → "berry", "eggs" → "egg"). */
    static String normalise(String text) {
        String[] words =
                text.toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", " ").trim().split(" ");
        StringBuilder out = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty()) continue;
            if (!out.isEmpty()) out.append(' ');
            out.append(singular(word));
        }
        return out.toString();
    }

    private static String singular(String word) {
        if (word.length() > 4 && word.endsWith("ies")) return word.substring(0, word.length() - 3) + "y";
        if (word.length() > 4 && (word.endsWith("oes") || word.endsWith("ches") || word.endsWith("shes")))
            return word.substring(0, word.length() - 2);
        if (word.length() > 3
                && word.endsWith("s")
                && !word.endsWith("ss")
                && !word.endsWith("us")
                && !word.endsWith("is")) return word.substring(0, word.length() - 1);
        return word;
    }

    private static List<String> split(String quantity) {
        List<String> out = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int depth = 0;
        for (char character : quantity.toCharArray()) {
            if (character == '(') depth++;
            if (character == ')') depth = Math.max(0, depth - 1);
            if (depth == 0 && (character == ',' || character == ';' || character == '+' || character == '\n')) {
                out.add(current.toString());
                current.setLength(0);
            } else current.append(character);
        }
        out.add(current.toString());
        return out;
    }

    /** The lines of "a and b" when every piece is a known food with a known amount; otherwise null. */
    private List<Line> splitOnAnd(String part, String foodName) {
        String[] pieces = part.split("(?i)\\s+(?:and|&|with)\\s+");
        if (pieces.length < 2) return null;
        List<Line> out = new ArrayList<>();
        for (String piece : pieces) {
            Line pieceLine = line(piece, null);
            if (pieceLine == null && isAmountOnly(piece) && !foodName.isEmpty()) pieceLine = line(piece, foodName);
            if (pieceLine == null) return null;
            out.add(pieceLine);
        }
        return out;
    }

    private static double round1(double value) {
        return Math.round(value * 10) / 10.0;
    }

    private void load() {
        try (var reader = new BufferedReader(new InputStreamReader(
                new ClassPathResource("nutrition/foods.csv").getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] columns = line.split(";", -1);
                Map<String, Double> units = new HashMap<>();
                if (columns.length > 6 && !columns[6].isBlank()) {
                    for (String unitEntry : columns[6].split("\\|")) {
                        String[] unitAndGrams = unitEntry.split("=");
                        units.put(unitAndGrams[0].trim(), Double.parseDouble(unitAndGrams[1].trim()));
                    }
                }
                String[] aliases = columns[1].split("\\|");
                Food food = new Food(
                        columns[0].trim(),
                        capitalise(aliases[0].trim()),
                        Double.parseDouble(columns[2]),
                        Double.parseDouble(columns[3]),
                        Double.parseDouble(columns[4]),
                        Double.parseDouble(columns[5]),
                        units,
                        columns.length > 7 && !columns[7].isBlank() ? columns[7].trim() : null);
                byKey.put(food.key(), food);
                for (String alias : aliases) names.add(Map.entry(normalise(alias), food));
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        names.sort((first, second) ->
                Integer.compare(second.getKey().length(), first.getKey().length()));
    }

    private static String capitalise(String text) {
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
