package com.gymtracker.seed;

import com.gymtracker.model.BodyPart;
import com.gymtracker.model.DietItem;
import com.gymtracker.model.Exercise;
import com.gymtracker.model.MobilityItem;

import java.util.ArrayList;
import java.util.List;

/**
 * Starter content for an empty database: the lean-bulk exercise library and diet plan
 * (context file, 4 Dec 2026). Notes hold each exercise's role and its equipment alternatives.
 * Rep ranges: main lifts are a top set (5-7) then back-off sets ~10% lighter (8-10).
 */
public final class SeedData {
    private SeedData() {}

    private static final String TOP = "5-7 / 8-10";

    public static List<Exercise> exercises(BodyPart part) {
        String[][] rows = switch (part) {
            case CHEST -> new String[][]{
                    {"Incline Barbell Bench Press 30°", "Barbell", "3", TOP, "Upper press. Top set + 2 back-off sets. Alt: Smith, machine"},
                    {"Incline Dumbbell Press 30°", "Dumbbell", "3", "8-10", "Upper press"},
                    {"Incline Dumbbell Fly 30°", "Dumbbell", "3", "10-15", "Upper fly. Alt: incline-bench cable fly"},
                    {"Low-to-High Cable Fly", "Cable", "3", "10-15", "Upper fly"},
                    {"Flat Barbell Bench Press", "Barbell", "3", TOP, "Middle press. Alt: Smith, machine"},
                    {"Flat Dumbbell Press", "Dumbbell", "3", "8-10", "Middle press"},
                    {"Push-Ups", "Bodyweight", "3", "10-20", "Middle press. Alt: deficit push-ups"},
                    {"Flat Dumbbell Fly", "Dumbbell", "3", "10-15", "Middle fly"},
                    {"Mid-Range Cable Fly", "Cable", "3", "10-15", "Middle fly. Alt: standing crossover, pec deck"},
                    {"Decline Barbell Bench Press", "Barbell", "3", "6-10", "Lower (later phase). Alt: Smith, machine"},
                    {"Decline Dumbbell Press", "Dumbbell", "3", "8-10", "Lower (later phase)"},
                    {"High-to-Low Cable Fly", "Cable", "3", "10-15", "Lower (later phase)"},
                    {"Dips (Chest Lean)", "Bodyweight", "3", "8-12", "Lower (later phase). Added"},
                    {"Dumbbell Pullover", "Dumbbell", "3", "10-12", "Other. Alt: cable pullover"},
                    {"Around the World", "Dumbbell", "3", "12-15", "Other. Low priority"}};
            case TRICEPS -> new String[][]{
                    {"Overhead Cable Extension (Rope)", "Cable", "3", "10-12", "Overhead. Do first. Added"},
                    {"Seated EZ-Bar Overhead Extension", "EZ Bar", "3", "8-12", "Overhead. Alt: seated overhead DB"},
                    {"Single-Arm Overhead DB Extension", "Dumbbell", "3", "10-12", "Overhead. Alt: cable"},
                    {"EZ-Bar Skull Crusher", "EZ Bar", "3", "8-12", "Lying. Alt: lying cable extension"},
                    {"Incline-Bench DB Extension", "Dumbbell", "3", "10-12", "Lying/incline. Added"},
                    {"Close-Grip Bench Press", "Barbell", "3", "6-10", "Compound. Alt: Smith"},
                    {"Triceps Dips", "Bodyweight", "3", "8-12", "Compound. Alt: assisted machine"},
                    {"Rope Pushdown", "Cable", "3", "10-15", "Pushdown"},
                    {"Straight-Bar Pushdown", "Cable", "3", "10-15", "Pushdown. Alt: V-bar"},
                    {"Reverse-Grip Bar Pushdown", "Cable", "3", "12-15", "Pushdown. Alt: single-arm reverse grip"},
                    {"Single-Arm Rope Pushdown", "Cable", "3", "12-15", "Pushdown. Alt: single-arm handle"}};
            case BACK -> new String[][]{
                    {"Pull-Ups", "Bodyweight", "3", "6-10", "Vertical pull. Alt: weighted, assisted"},
                    {"Lat Pulldown (Wide)", "Cable", "3", "8-12", "Vertical pull"},
                    {"Lat Pulldown (Close)", "Cable", "3", "8-12", "Vertical pull. Alt: neutral, reverse grip"},
                    {"Single-Arm Lat Pulldown", "Cable", "3", "10-12", "Vertical pull. Alt: half-kneeling (recommended for APT)"},
                    {"Straight-Arm Pulldown", "Cable", "3", "12-15", "Vertical pull. Added"},
                    {"Seated Cable Row (Elbows In)", "Cable", "3", "8-12", "Row, elbows in/mid"},
                    {"Wide-Grip Seated Cable Row (Elbows Out)", "Cable", "3", "10-12", "Row, elbows out"},
                    {"T-Bar Row", "Barbell", "3", "8-10", "Row. Prefer chest-supported. Alt: landmine"},
                    {"One-Arm DB Row on Bench", "Dumbbell", "3", "8-12", "Row. Alt: single-arm cable row"},
                    {"Chest-Supported Incline DB Row", "Dumbbell", "3", "8-12", "Row. Added. Alt: seal row, machine row"},
                    {"Meadows Row", "Barbell", "3", "8-12", "Row. Added"},
                    {"45° Back Extension (Glute-Focused)", "Bench", "3", "10-15", "Hip hinge. Stop at a straight line, no arching. Added. Alt: cable pull-through"}};
            case BICEPS -> new String[][]{
                    {"Incline Bench DB Curl", "Dumbbell", "3", "8-12", "Stretch curl. Do first"},
                    {"Bayesian Cable Curl", "Cable", "3", "10-12", "Stretch curl. Added"},
                    {"EZ Preacher Curl", "EZ Bar", "3", "8-12", "Preacher. Alt: machine, single-arm DB"},
                    {"Concentration Curl", "Dumbbell", "3", "10-12", "Peak"},
                    {"Spider Curl", "Dumbbell", "3", "10-12", "Peak. Added"},
                    {"Barbell Curl", "Barbell", "3", "8-10", "Standing"},
                    {"EZ-Bar (Zigzag) Curl", "EZ Bar", "3", "8-12", "Standing"},
                    {"Dumbbell Curl", "Dumbbell", "3", "8-12", "Standing"},
                    {"Cable Curl (Bar)", "Cable", "3", "10-15", "Standing. Alt: rope"},
                    {"One-Hand Cable Curl", "Cable", "3", "10-15", "Standing"},
                    {"Hammer Curl", "Dumbbell", "3", "8-12", "Thickness. Alt: cross-body, rope"},
                    {"Reverse-Grip EZ Curl", "EZ Bar", "3", "10-12", "Thickness. Added"}};
            case SHOULDERS -> new String[][]{
                    {"Barbell Front Press", "Barbell", "3", TOP, "Press. Do first. Alt: seated Smith, machine (seated preferred for APT)"},
                    {"Behind-the-Neck Press", "Barbell", "3", "8-10", "Press. Only with good mobility, bar to ear level"},
                    {"Seated DB Press", "Dumbbell", "3", "8-10", "Press"},
                    {"Arnold Press", "Dumbbell", "3", "8-12", "Press"},
                    {"Pike Push-Ups", "Bodyweight", "3", "8-12", "Press"},
                    {"DB Lateral Raise", "Dumbbell", "3", "12-15", "Side. Alt: lean-away, machine"},
                    {"Cable Lateral Raise", "Cable", "3", "12-15", "Side. Alt: behind-back"},
                    {"Upright Row (Wide Grip)", "Barbell", "3", "10-12", "Side. Wide grip, to lower chest"},
                    {"Cable Y-Raise", "Cable", "3", "12-15", "Side. Added"},
                    {"Front Raise", "Dumbbell", "3", "10-12", "Front. Optional"},
                    {"Rear Delt DB Raise", "Dumbbell", "3", "12-15", "Rear. Alt: chest-supported"},
                    {"Rear Delt Cable Fly", "Cable", "3", "12-15", "Rear. Alt: reverse pec deck"},
                    {"Face Pull", "Cable", "3", "12-15", "Rear. Added"},
                    {"DB Shrug", "Dumbbell", "3", "10-12", "Traps"},
                    {"Barbell Shrug (Front)", "Barbell", "3", "10-12", "Traps"},
                    {"Barbell Shrug (Behind Back)", "Barbell", "3", "10-12", "Traps"}};
            case LEGS -> new String[][]{
                    {"Back Squat (High-Bar)", "Barbell", "3", TOP, "Legs A (Tue). Alt: Smith"},
                    {"Front Squat", "Barbell", "3", TOP, "Legs A (Tue)"},
                    {"Hack Squat", "Machine", "3", "8-12", "Legs A (Tue). Alt: pendulum squat"},
                    {"Leg Press", "Machine", "3", "8-12", "Legs A (Tue)"},
                    {"Bulgarian Split Squat", "Dumbbell", "3", "8-12", "Legs A (Tue)"},
                    {"DB Walking Lunge", "Dumbbell", "3", "10-12", "Legs A (Tue). Alt: reverse lunge"},
                    {"Goblet Cossack Squat", "Dumbbell", "3", "6-8", "Legs A (Tue). Reps per side"},
                    {"Leg Extension", "Machine", "3", "10-15", "Legs A (Tue)"},
                    {"Adductor Machine", "Machine", "3", "12-15", "Legs A (Tue)"},
                    {"Standing Calf Raise", "Machine", "3", "10-15", "Legs A (Tue). Alt: leg-press calf raise"},
                    {"Romanian Deadlift", "Barbell", "3", TOP, "Legs B (Fri). Alt: DB RDL"},
                    {"Trap-Bar Deadlift", "Trap Bar", "3", TOP, "Legs B (Fri). Heavy, alternate blocks. Alt: conventional"},
                    {"Single-Leg RDL", "Dumbbell", "3", "8-12", "Legs B (Fri). Alt: B-stance RDL"},
                    {"Seated Leg Curl", "Machine", "3", "10-12", "Legs B (Fri). Alt: lying leg curl"},
                    {"Nordic Curl", "Bodyweight", "3", "4-8", "Legs B (Fri)"},
                    {"Seated Calf Raise", "Machine", "3", "12-15", "Legs B (Fri)"}};
            case GLUTES -> new String[][]{
                    {"Barbell Hip Thrust", "Barbell", "3", TOP, "Legs B (Fri), always. Finish with glutes. Alt: machine"},
                    {"Cable Pull-Through", "Cable", "3", "10-15", "Legs B (Fri)"},
                    {"Hip Abduction Machine", "Machine", "3", "12-20", "Legs B (Fri). Alt: banded walk"},
                    {"Cable Kickback", "Cable", "3", "12-15", "Legs B (Fri)"}};
            case ABS -> new String[][]{
                    {"Dead Bug", "Bodyweight", "3", "8", "Core, Legs A (Tue). Reps per side"},
                    {"RKC Plank", "Bodyweight", "3", "20-30", "Core, Legs A (Tue). Reps = seconds"},
                    {"Pallof Press", "Cable", "3", "10-12", "Core, Legs B (Fri). Reps per side"},
                    {"Hanging Knee Raise / Pelvis Curl", "Bodyweight", "3", "10-15", "Core, Legs B (Fri). Alt: reverse crunch"},
                    {"Side Plank", "Bodyweight", "2", "30-45", "Daily hip routine. Reps = seconds per side"}};
        };
        List<Exercise> list = new ArrayList<>();
        for (int i = 0; i < rows.length; i++) {
            String[] r = rows[i];
            list.add(new Exercise(i + 1, r[0], r[1], Integer.parseInt(r[2]), r[3], r[4]));
        }
        return list;
    }

    /** Lean-bulk diet: ≈2,660 kcal · 179 g protein · 334 g carbs · 73 g fat. Weights raw/dry. */
    public static List<DietItem> dietPlan() {
        Object[][] rows = {
                {"05:50 · Before training", "Banana + creatine water",
                        "Banana 120 g, water with 5 g creatine", 107, 1, 27, 0},
                {"07:45 · Breakfast (post-training)", "Eggs, spinach, oats & whey",
                        "3 eggs (150 g), olive oil 5 g, spinach 50 g, oats 50 g in water, maple syrup 10 g, whey 1 scoop",
                        606, 57, 46, 24},
                {"10:30 · Office snack", "Nuts, seeds & fruit",
                        "Walnuts 20 g, almonds 15 g, pumpkin seeds 10 g, orange 150 g, berries 50 g", 373, 11, 32, 26},
                {"13:30 · Lunch", "Air-fried chicken & rice",
                        "Chicken breast 170 g (air-fried), basmati rice 100 g, carrot 75 g, cucumber 75 g", 611, 47, 90, 5},
                {"16:30 · Snack", "Banana, peanut butter & brown bread",
                        "Banana 120 g, peanut butter 20 g, brown bread 1 slice (30 g)", 299, 9, 44, 12},
                {"20:15 · Dinner", "Air-fried chicken, rice & lentils",
                        "Chicken breast 180 g (air-fried), basmati rice 95 g, canned lentils 60 g (rinsed), cucumber 75 g, red capsicum 75 g",
                        667, 54, 95, 6},
        };
        List<DietItem> plan = new ArrayList<>();
        for (int i = 0; i < rows.length; i++) {
            Object[] r = rows[i];
            plan.add(new DietItem(i + 1, (String) r[0], (String) r[1], (String) r[2], (Integer) r[3],
                    ((Integer) r[4]).doubleValue(), ((Integer) r[5]).doubleValue(), ((Integer) r[6]).doubleValue()));
        }
        return plan;
    }

    /** Leg-day routines from the lean-bulk context file. */
    public static List<MobilityItem> mobility() {
        String a = "Legs A", b = "Legs B", w = "Warm-up", f = "Flexibility";
        String[][] rows = {
                {a, w, "Bike", "3 min", ""},
                {a, w, "Half-kneeling hip flexor stretch", "30 s / side", ""},
                {a, w, "Knee-to-wall ankle rocks", "10 / side", ""},
                {a, w, "Bodyweight Cossack squat", "6 / side", ""},
                {a, w, "Goblet squat hold", "2 × 20 s", ""},
                {a, f, "Couch stretch", "2 × 60 s / side", ""},
                {a, f, "Deep squat hold", "2 × 45 s", ""},
                {a, f, "Frog stretch", "2 × 60 s", "Alt: butterfly stretch"},
                {a, f, "Straight-knee wall calf stretch", "2 × 45 s / side", ""},
                {b, w, "Bike", "3 min", ""},
                {b, w, "Leg swings", "10 each direction", ""},
                {b, w, "90/90 hip switches", "8 / side", ""},
                {b, w, "Glute bridge with posterior tilt", "× 12", ""},
                {b, w, "Hip hinge drill", "× 10", ""},
                {b, f, "Supine strap hamstring stretch", "2 × 60 s / side", ""},
                {b, f, "Pigeon stretch", "2 × 60 s / side", "Alt: figure-4 stretch"},
                {b, f, "Half-kneeling hip flexor stretch", "2 × 60 s / side", ""},
                {b, f, "Bent-knee wall calf stretch", "2 × 45 s / side", ""},
                {b, f, "Child's pose", "60 s", ""},
        };
        List<MobilityItem> items = new ArrayList<>();
        for (int i = 0; i < rows.length; i++) {
            String[] r = rows[i];
            items.add(new MobilityItem(i + 1, r[0], r[1], r[2], r[3], r[4]));
        }
        return items;
    }
}
