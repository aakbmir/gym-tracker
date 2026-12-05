package com.gymtracker.service;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
    public record Food(String key, String name, double kcal, double protein, double carbs, double fat,
                       Map<String, Double> units, String cookedKey) {}

    /** One recognised part of the quantity. */
    public record Line(String text, String food, double grams, int calories, double protein, double carbs, double fat) {}

    /** The total, what was recognised, and the parts that could not be worked out. */
    public record Estimate(int calories, double protein, double carbs, double fat, List<Line> lines, List<String> unknown) {
        public boolean complete() { return unknown.isEmpty() && !lines.isEmpty(); }
    }

    private static final Pattern BRACKET_GRAMS = Pattern.compile("\\((?:[^)]*?)(\\d+(?:\\.\\d+)?)\\s*(g|gm|gms|grams?|ml)\\b[^)]*\\)");
    private static final Pattern BRACKETS = Pattern.compile("\\([^)]*\\)");
    private static final Pattern AMOUNT = Pattern.compile(
            "(\\d+(?:\\.\\d+)?(?:/\\d+)?|½|¼|¾|half|one|two|three|four|five|six|a|an)\\s*"
                    + "(kg|kgs|g|gm|gms|grams?|ml|millilit(?:re|er)s?|l|lit(?:re|er)s?|scoops?|slices?|tbsps?|tablespoons?|tsps?|teaspoons?|cups?|pcs?|pieces?|x)?(?![a-z])");
    private static final Set<String> COOKED_WORDS = Set.of("cooked", "boiled", "steamed", "grilled", "roasted", "baked");
    private static final Map<String, Double> WORD_NUMBERS = Map.of("½", 0.5, "¼", 0.25, "¾", 0.75, "half", 0.5,
            "one", 1.0, "two", 2.0, "three", 3.0, "four", 4.0, "five", 5.0, "six", 6.0);

    private final Map<String, Food> byKey = new LinkedHashMap<>();
    /** Normalised name → food, longest names first so "peanut butter" wins over "butter". */
    private final List<Map.Entry<String, Food>> names = new ArrayList<>();

    public NutritionService() {
        load();
    }

    public Collection<Food> foods() { return byKey.values(); }

    public Estimate estimate(String food, String quantity) {
        String q = quantity == null ? "" : quantity.trim();
        String f = food == null ? "" : food.trim();
        List<String> parts = q.isEmpty() ? List.of(f) : split(q);
        List<Line> lines = new ArrayList<>();
        List<String> unknown = new ArrayList<>();
        for (String part : parts) {
            if (part.isBlank()) continue;
            boolean amountOnly = isAmountOnly(part);
            Line line = line(part, null);
            // Just an amount ("200 g", "3"): the food name says what it is ("Oats" + "60 g, milk 200 ml").
            if (line == null && amountOnly && !f.isEmpty()) line = line(part, f);
            if (line == null) unknown.add(amountOnly && !f.isEmpty() ? f + " " + part.trim() : part.trim());
            else lines.add(line);
        }
        double p = 0, c = 0, fat = 0;
        int kcal = 0;
        for (Line l : lines) {
            kcal += l.calories();
            p += l.protein();
            c += l.carbs();
            fat += l.fat();
        }
        return new Estimate(kcal, round1(p), round1(c), round1(fat), lines, unknown);
    }

    /** True for "200 g", "3", "2 slices", "1 scoop (30 g)": an amount with no food words. */
    private static boolean isAmountOnly(String part) {
        String t = BRACKETS.matcher(part.toLowerCase(Locale.ROOT)).replaceAll(" ");
        t = AMOUNT.matcher(t).replaceAll(" ")
                .replaceAll("\\b(cooked|boiled|steamed|grilled|roasted|baked|raw|dry|uncooked|fried|air fried|of|approx|about)\\b", " ");
        return t.replaceAll("[^a-z]", "").isEmpty() && part.matches(".*\\d.*|.*\\b(half|one|two|three|four|five|six)\\b.*");
    }

    /** Works out one part such as "oats 50 g in water"; null if the food or the amount is unknown. */
    private Line line(String part, String foodName) {
        String lower = part.toLowerCase(Locale.ROOT);
        Double bracketGrams = null;
        Matcher bm = BRACKET_GRAMS.matcher(lower);
        if (bm.find()) bracketGrams = Double.parseDouble(bm.group(1));
        String text = BRACKETS.matcher(lower).replaceAll(" ");

        String nameText = normalise(foodName == null ? text : foodName.toLowerCase(Locale.ROOT));
        List<int[]> hits = findFoods(nameText);
        if (hits.isEmpty()) return null;

        // Amounts in the text, ignoring words that are part of a food name ("a" in "banana" never matches: whole words only).
        List<Amount> amounts = amounts(text);
        Amount amount = amounts.stream().filter(a -> a.massUnit()).findFirst()
                .orElse(amounts.isEmpty() ? null : amounts.get(0));

        // Several foods in one part ("water with 5 g creatine"): take the one nearest to the amount.
        int[] hit = hits.get(0);
        if (hits.size() > 1 && amount != null && foodName == null) {
            int pos = positionInNormalised(text, amount.start());
            hit = hits.stream().min(Comparator.comparingInt(h -> Math.min(Math.abs(h[0] - pos), Math.abs(h[1] - pos)))).orElse(hit);
        }
        Food food = names.get(hit[2]).getValue();
        boolean cooked = Arrays.stream(normalise(lower).split(" ")).anyMatch(COOKED_WORDS::contains);
        if (cooked && food.cookedKey() != null && byKey.containsKey(food.cookedKey())) food = byKey.get(food.cookedKey());

        Double grams = bracketGrams != null ? bracketGrams : amount == null ? food.units().get("piece") : amount.grams(food);
        if (grams == null) return null;
        double factor = grams / 100.0;
        return new Line(part.trim(), food.name(), round1(grams), (int) Math.round(food.kcal() * factor),
                round1(food.protein() * factor), round1(food.carbs() * factor), round1(food.fat() * factor));
    }

    private record Amount(double value, String unit, int start) {
        boolean massUnit() { return unit != null && (unit.startsWith("k") || unit.startsWith("g") || unit.startsWith("m") || unit.startsWith("l")); }

        Double grams(Food f) {
            if (unit == null || unit.startsWith("p") || unit.equals("x")) {
                Double piece = f.units().get("piece");
                return piece == null ? null : value * piece;
            }
            if (unit.startsWith("kg")) return value * 1000;
            if (unit.startsWith("g")) return value;
            if (unit.startsWith("m")) return value; // ml ≈ g
            if (unit.startsWith("l")) return value * 1000;
            if (unit.startsWith("scoop")) return value * f.units().getOrDefault("scoop", 30.0);
            if (unit.startsWith("slice")) return value * f.units().getOrDefault("slice", f.units().getOrDefault("piece", 30.0));
            if (unit.startsWith("tb") || unit.startsWith("table")) return value * f.units().getOrDefault("tbsp", 15.0);
            if (unit.startsWith("ts") || unit.startsWith("tea")) return value * f.units().getOrDefault("tsp", 5.0);
            if (unit.startsWith("cup")) return value * f.units().getOrDefault("cup", 240.0);
            return null;
        }
    }

    private static List<Amount> amounts(String text) {
        List<Amount> out = new ArrayList<>();
        Matcher m = AMOUNT.matcher(text);
        while (m.find()) {
            if (m.start() > 0 && Character.isLetter(text.charAt(m.start() - 1))) continue;
            String n = m.group(1);
            boolean wordNumber = !Character.isDigit(n.charAt(0));
            if ((n.equals("a") || n.equals("an")) && m.group(2) == null) continue; // "a" alone is not "1"
            double v;
            if (n.equals("a") || n.equals("an")) v = 1;
            else if (wordNumber) v = WORD_NUMBERS.getOrDefault(n, 1.0);
            else if (n.contains("/")) {
                String[] fr = n.split("/");
                v = Double.parseDouble(fr[0]) / Double.parseDouble(fr[1]);
            } else v = Double.parseDouble(n);
            out.add(new Amount(v, m.group(2), m.start()));
        }
        return out;
    }

    /** Matches food names as whole words; returns [start, end, index into names] without overlaps. */
    private List<int[]> findFoods(String normalised) {
        String padded = " " + normalised + " ";
        List<int[]> hits = new ArrayList<>();
        boolean[] used = new boolean[padded.length()];
        for (int i = 0; i < names.size(); i++) {
            String n = " " + names.get(i).getKey() + " ";
            int from = 0, idx;
            while ((idx = padded.indexOf(n, from)) >= 0) {
                int s = idx + 1, e = idx + n.length() - 1;
                boolean free = true;
                for (int k = s; k < e; k++) if (used[k]) { free = false; break; }
                if (free) {
                    for (int k = s; k < e; k++) used[k] = true;
                    hits.add(new int[]{s - 1, e - 1, i});
                }
                from = idx + 1;
            }
        }
        hits.sort(Comparator.comparingInt(h -> h[0]));
        return hits;
    }

    /** Approximate position of a raw-text index within its normalised form (same word count before it). */
    private static int positionInNormalised(String raw, int rawIndex) {
        return normalise(raw.substring(0, Math.min(rawIndex, raw.length()))).length() + 1;
    }

    /** Lower case, letters only, single spaces, words singular ("berries" → "berry", "eggs" → "egg"). */
    static String normalise(String s) {
        String[] words = s.toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", " ").trim().split(" ");
        StringBuilder out = new StringBuilder();
        for (String w : words) {
            if (w.isEmpty()) continue;
            if (!out.isEmpty()) out.append(' ');
            out.append(singular(w));
        }
        return out.toString();
    }

    private static String singular(String w) {
        if (w.length() > 4 && w.endsWith("ies")) return w.substring(0, w.length() - 3) + "y";
        if (w.length() > 4 && (w.endsWith("oes") || w.endsWith("ches") || w.endsWith("shes"))) return w.substring(0, w.length() - 2);
        if (w.length() > 3 && w.endsWith("s") && !w.endsWith("ss") && !w.endsWith("us") && !w.endsWith("is")) return w.substring(0, w.length() - 1);
        return w;
    }

    private static List<String> split(String quantity) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        int depth = 0;
        for (char ch : quantity.toCharArray()) {
            if (ch == '(') depth++;
            if (ch == ')') depth = Math.max(0, depth - 1);
            if (depth == 0 && (ch == ',' || ch == ';' || ch == '+' || ch == '\n')) {
                out.add(cur.toString());
                cur.setLength(0);
            } else cur.append(ch);
        }
        out.add(cur.toString());
        List<String> result = new ArrayList<>();
        for (String s : out) result.addAll(Arrays.asList(s.split("(?i)\\s+(?:and|&)\\s+")));
        return result;
    }

    private static double round1(double d) { return Math.round(d * 10) / 10.0; }

    private void load() {
        try (var in = new BufferedReader(new InputStreamReader(new ClassPathResource("nutrition/foods.csv").getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] c = line.split(";", -1);
                Map<String, Double> units = new HashMap<>();
                if (c.length > 6 && !c[6].isBlank()) {
                    for (String u : c[6].split("\\|")) {
                        String[] kv = u.split("=");
                        units.put(kv[0].trim(), Double.parseDouble(kv[1].trim()));
                    }
                }
                String[] aliases = c[1].split("\\|");
                Food food = new Food(c[0].trim(), capitalise(aliases[0].trim()), Double.parseDouble(c[2]), Double.parseDouble(c[3]),
                        Double.parseDouble(c[4]), Double.parseDouble(c[5]), units, c.length > 7 && !c[7].isBlank() ? c[7].trim() : null);
                byKey.put(food.key(), food);
                for (String a : aliases) names.add(Map.entry(normalise(a), food));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        names.sort((a, b) -> Integer.compare(b.getKey().length(), a.getKey().length()));
    }

    private static String capitalise(String s) { return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1); }
}
