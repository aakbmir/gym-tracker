package com.gymtracker;

import com.gymtracker.model.BodyPart;
import com.gymtracker.service.DietService;
import com.gymtracker.service.WeightService;
import com.gymtracker.service.WorkoutService;
import com.gymtracker.storage.ExcelStore;
import com.gymtracker.storage.SheetData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** First start on an empty database imports the Excel files of the earlier version. */
@SpringBootTest
class LegacyExcelImportTest {

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) throws Exception {
        Path dir = Files.createTempDirectory("legacy");
        ExcelStore x = new ExcelStore();
        x.write(dir.resolve("chest.xlsx"), List.of(
                new SheetData("Exercises", List.of("ID", "Exercise", "Equipment", "Target Sets", "Target Reps", "Notes"),
                        List.of(List.of(7, "My Bench", "Barbell", 4, "6-8", "mine"),
                                List.of(9, "My Fly", "Cable", 3, "12", ""))),
                new SheetData("Workout Log", List.of("Date", "Exercise ID", "Exercise", "Set", "Reps", "Weight (kg)", "Notes"),
                        List.of(List.of("2026-12-01", 7, "My Bench", 1, 8, 62.5, "good"),
                                List.of("2026-12-01", 7, "My Bench", 2, 7, 62.5, "")))));
        x.write(dir.resolve("diet.xlsx"), List.of(
                new SheetData("Diet Plan", List.of("ID", "Meal", "Food", "Quantity", "Calories (kcal)", "Protein (g)", "Carbs (g)", "Fat (g)"),
                        List.of(List.of(3, "Lunch", "Chicken & rice", "200 g", 600, 45, 80, 6))),
                new SheetData("Daily Log", List.of("Date", "Item ID", "Meal", "Food", "Calories (kcal)", "Protein (g)", "Carbs (g)", "Fat (g)"),
                        List.of(List.of("2026-12-01", 3, "Lunch", "Chicken & rice", 600, 45, 80, 6),
                                List.of("2026-12-01", -1, "Snack", "Protein bar", 200, 20, 20, 7)))));
        x.write(dir.resolve("bodyweight.xlsx"), List.of(
                new SheetData("Weigh-ins", List.of("Date", "Weight (kg)", "Notes"),
                        List.of(List.of("2026-11-30", 71.0, ""), List.of("2026-12-02", 71.4, "same week"),
                                List.of("2026-12-07", 71.6, "")))));
        r.add("gymtracker.data-dir", dir::toString);
        // -Dtest.pg.legacy=jdbc:postgresql://... runs this class against PostgreSQL instead of H2.
        String pg = System.getProperty("test.pg.legacy");
        r.add("spring.datasource.url", () -> pg != null ? pg
                : "jdbc:h2:mem:legacy;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        if (pg != null) r.add("spring.datasource.username", () -> System.getProperty("test.pg.user", "postgres"));
    }

    @Autowired WorkoutService workouts;
    @Autowired DietService diet;
    @Autowired WeightService weights;

    @Test
    void importsExercisesAndTheirLog() {
        var chest = workouts.exercises(BodyPart.CHEST);
        assertThat(chest).extracting("name").containsExactly("My Bench", "My Fly");
        var history = workouts.history(BodyPart.CHEST, chest.get(0).id());
        assertThat(history).hasSize(1);
        assertThat(history.get(0).sets()).hasSize(2);
        assertThat(history.get(0).topWeight()).isEqualTo(62.5);
        // Parts without a file get the starter library.
        assertThat(workouts.exercises(BodyPart.BACK)).hasSize(12);
    }

    @Test
    void importsDietPlanTicksAndExtras() {
        var day = diet.day(LocalDate.of(2026, 12, 1));
        assertThat(diet.plan()).hasSize(1);
        assertThat(day.consumedCalories()).isEqualTo(800);
        assertThat(day.extras()).extracting("food").containsExactly("Protein bar");
        assertThat(day.isTaken(diet.plan().get(0).id())).isTrue();
    }

    @Test
    void keepsOneWeighInPerWeekAndSeedsMissingRoutines() {
        assertThat(weights.weighIns()).extracting("weight").containsExactly(71.4, 71.6);
        // No mobility.xlsx: the starter leg-day warm-ups and stretches become Legs / Glutes exercises.
        assertThat(workouts.exercises(BodyPart.LEGS)).extracting("name").contains("Couch stretch");
        assertThat(workouts.exercises(BodyPart.GLUTES)).extracting("name").contains("Pigeon stretch");
    }
}
