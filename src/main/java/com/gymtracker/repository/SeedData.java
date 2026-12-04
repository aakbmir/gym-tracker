package com.gymtracker.repository;

import com.gymtracker.model.BodyPart;
import com.gymtracker.model.DietItem;
import com.gymtracker.model.Exercise;

import java.util.ArrayList;
import java.util.List;

/** Starter content written the first time a data file is missing. Edit freely in the app. */
final class SeedData {
    private SeedData() {}

    static List<Exercise> exercises(BodyPart part) {
        List<Exercise> list = new ArrayList<>();
        String[][] rows = switch (part) {
            case CHEST -> new String[][]{
                    {"Flat Barbell Bench Press", "Barbell", "4", "8-10"},
                    {"Incline Dumbbell Press", "Dumbbell", "4", "8-12"},
                    {"Decline Bench Press", "Barbell", "3", "8-10"},
                    {"Cable Crossover Fly", "Cable", "3", "12-15"},
                    {"Pec Deck Machine", "Machine", "3", "12-15"},
                    {"Push-Ups", "Bodyweight", "3", "15-20"}};
            case TRICEPS -> new String[][]{
                    {"Rope Pushdown", "Cable", "4", "10-12"},
                    {"Overhead Dumbbell Extension", "Dumbbell", "3", "10-12"},
                    {"Skull Crushers", "EZ Bar", "3", "8-10"},
                    {"Close-Grip Bench Press", "Barbell", "3", "8-10"},
                    {"Bench Dips", "Bodyweight", "3", "12-15"}};
            case BACK -> new String[][]{
                    {"Deadlift", "Barbell", "4", "5-6"},
                    {"Lat Pulldown", "Cable", "4", "10-12"},
                    {"Seated Cable Row", "Cable", "3", "10-12"},
                    {"Bent-Over Barbell Row", "Barbell", "4", "8-10"},
                    {"Pull-Ups", "Bodyweight", "3", "6-10"},
                    {"Single-Arm Dumbbell Row", "Dumbbell", "3", "10-12"}};
            case BICEPS -> new String[][]{
                    {"Barbell Curl", "Barbell", "4", "8-10"},
                    {"Hammer Curl", "Dumbbell", "3", "10-12"},
                    {"Preacher Curl", "EZ Bar", "3", "10-12"},
                    {"Incline Dumbbell Curl", "Dumbbell", "3", "10-12"},
                    {"Cable Curl", "Cable", "3", "12-15"}};
            case SHOULDERS -> new String[][]{
                    {"Overhead Barbell Press", "Barbell", "4", "6-8"},
                    {"Seated Dumbbell Shoulder Press", "Dumbbell", "4", "8-10"},
                    {"Lateral Raise", "Dumbbell", "4", "12-15"},
                    {"Front Raise", "Dumbbell", "3", "10-12"},
                    {"Rear Delt Fly", "Machine", "3", "12-15"},
                    {"Face Pull", "Cable", "3", "12-15"}};
            case LEGS -> new String[][]{
                    {"Back Squat", "Barbell", "4", "6-8"},
                    {"Leg Press", "Machine", "4", "10-12"},
                    {"Romanian Deadlift", "Barbell", "3", "8-10"},
                    {"Leg Extension", "Machine", "3", "12-15"},
                    {"Lying Leg Curl", "Machine", "3", "10-12"},
                    {"Standing Calf Raise", "Machine", "4", "12-15"}};
            case GLUTES -> new String[][]{
                    {"Barbell Hip Thrust", "Barbell", "4", "8-12"},
                    {"Bulgarian Split Squat", "Dumbbell", "3", "10-12"},
                    {"Cable Kickback", "Cable", "3", "12-15"},
                    {"Glute Bridge", "Bodyweight", "3", "15-20"},
                    {"Hip Abduction Machine", "Machine", "3", "15-20"}};
            case ABS -> new String[][]{
                    {"Crunches", "Bodyweight", "3", "15-20"},
                    {"Hanging Leg Raise", "Bodyweight", "3", "10-15"},
                    {"Plank (seconds)", "Bodyweight", "3", "45-60"},
                    {"Russian Twist", "Plate", "3", "20"},
                    {"Cable Crunch", "Cable", "3", "12-15"},
                    {"Ab Wheel Rollout", "Ab Wheel", "3", "8-12"}};
        };
        for (int i = 0; i < rows.length; i++) {
            String[] r = rows[i];
            list.add(new Exercise(i + 1, r[0], r[1], Integer.parseInt(r[2]), r[3], ""));
        }
        return list;
    }

    /** Placeholder plan until the real diet context file is imported. */
    static List<DietItem> dietPlan() {
        Object[][] rows = {
                {"Breakfast", "Rolled oats cooked in milk", "60 g oats + 200 ml milk", 330, 15},
                {"Breakfast", "Boiled eggs", "3 whole", 210, 18},
                {"Breakfast", "Banana", "1 medium", 105, 1},
                {"Mid-Morning", "Greek yogurt", "150 g", 130, 15},
                {"Mid-Morning", "Almonds", "20 g", 120, 4},
                {"Lunch", "Grilled chicken breast", "200 g", 330, 62},
                {"Lunch", "Brown rice", "1 cup cooked", 215, 5},
                {"Lunch", "Mixed green salad", "1 bowl", 50, 2},
                {"Pre-Workout", "Black coffee", "1 cup", 5, 0},
                {"Pre-Workout", "Apple", "1 medium", 95, 0},
                {"Post-Workout", "Whey protein shake", "1 scoop in water", 120, 24},
                {"Dinner", "Grilled fish or paneer", "150 g", 250, 30},
                {"Dinner", "Sauteed vegetables", "1 bowl", 100, 3},
                {"Dinner", "Whole wheat chapati", "2 pieces", 240, 8},
        };
        List<DietItem> plan = new ArrayList<>();
        for (int i = 0; i < rows.length; i++) {
            Object[] r = rows[i];
            plan.add(new DietItem(i + 1, (String) r[0], (String) r[1], (String) r[2],
                    (Integer) r[3], ((Integer) r[4]).doubleValue()));
        }
        return plan;
    }
}
