package com.gymtracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.gymtracker.model.BodyPart;
import com.gymtracker.service.DietService;
import com.gymtracker.service.WorkoutService;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class GymTrackerApplicationTests {

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        // -Dtest.pg.app=jdbc:postgresql://... runs this class against PostgreSQL instead of H2.
        String postgresUrl = System.getProperty("test.pg.app");
        registry.add(
                "spring.datasource.url",
                () -> postgresUrl != null
                        ? postgresUrl
                        : "jdbc:h2:mem:app;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS gym");
        if (postgresUrl != null)
            registry.add("spring.datasource.username", () -> System.getProperty("test.pg.user", "postgres"));
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    WorkoutService workouts;

    @Autowired
    DietService diet;

    @Autowired
    com.gymtracker.service.WorkoutPlanService plans;

    @Test
    void emptyDatabaseIsSeededWithTheLeanBulkContent() {
        for (BodyPart part : BodyPart.values())
            assertThat(workouts.exercises(part)).isNotEmpty();
        assertThat(diet.plan()).hasSize(6);
    }

    @Test
    void starterDietPlanMatchesTheNutritionTable() {
        for (var item : diet.plan()) {
            var estimate = new com.gymtracker.service.NutritionService().estimate(item.food(), item.quantity());
            System.out.printf(
                    "%-40s plan %4d kcal  calc %4d kcal  P %5.1f/%5.1f  %s%n",
                    item.food(),
                    item.calories(),
                    estimate.calories(),
                    estimate.protein(),
                    item.protein(),
                    estimate.unknown());
            assertThat(estimate.unknown()).as(item.food()).isEmpty();
            assertThat((double) estimate.calories())
                    .as(item.food() + " kcal")
                    .isCloseTo(item.calories(), within(item.calories() * 0.08 + 10));
            assertThat(estimate.protein())
                    .as(item.food() + " protein")
                    .isCloseTo(item.protein(), within(item.protein() * 0.12 + 2));
        }
    }

    @Test
    void backupDownloadContainsEveryTable() throws Exception {
        byte[] xlsx = mvc.perform(get("/export"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("gym-tracker-backup-")))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();
        try (var workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(xlsx))) {
            assertThat(workbook.getNumberOfSheets()).isEqualTo(6);
            assertThat(workbook.getSheet("Exercises").getLastRowNum()).isGreaterThan(80);
            assertThat(workbook.getSheet("Diet Plan").getRow(1).getCell(2).getStringCellValue())
                    .isEqualTo("Banana + creatine water");
        }
    }

    @Test
    void everyPageRenders() throws Exception {
        for (String url : new String[] {
            "/",
            "/workouts",
            "/workouts/chest",
            "/workouts/abs",
            "/track",
            "/track?parts=biceps",
            "/track?parts=chest,triceps",
            "/track/chest/1",
            "/calendar",
            "/calendar?month=2026-01",
            "/day/2026-01-05",
            "/diet",
            "/diet?date=2026-01-01",
            "/diet/plan",
            "/weight",
            "/today",
            "/today?date=2026-01-01",
            "/diet/history",
            "/diet/history?range=7",
            "/diet/history?range=0",
            "/diet/history?range=999"
        }) {
            mvc.perform(get(url)).andExpect(status().isOk());
        }
        mvc.perform(get("/workouts/nope")).andExpect(status().isNotFound());
        int chestId = workouts.exercises(BodyPart.CHEST).get(0).id();
        mvc.perform(get("/track/legs/" + chestId)).andExpect(status().isNotFound());
    }

    @Test
    void choosingExercisesBuildsTodaysWorkoutWithDoneTicks() throws Exception {
        LocalDate day = LocalDate.of(2026, 3, 2);
        var chest = workouts.exercises(BodyPart.CHEST);
        var triceps = workouts.exercises(BodyPart.TRICEPS);
        int bench = chest.get(0).id(),
                fly = chest.get(1).id(),
                pushdown = triceps.get(0).id();

        mvc.perform(post("/today")
                        .param("date", day.toString())
                        .param("parts", "chest", "triceps")
                        .param("exerciseIds", String.valueOf(bench), String.valueOf(pushdown)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/today?date=" + day));

        // Only the picked exercises are listed.
        mvc.perform(get("/today").param("date", day.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(chest.get(0).name())))
                .andExpect(content().string(containsString(triceps.get(0).name())))
                .andExpect(content()
                        .string(org.hamcrest.Matchers.not(
                                containsString(">" + chest.get(1).name() + "<"))))
                .andExpect(content().string(containsString("exercises done")));

        mvc.perform(post("/today/toggle")
                        .param("date", day.toString())
                        .param("exerciseId", String.valueOf(pushdown))
                        .param("completed", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.done").value(1))
                .andExpect(jsonPath("$.total").value(2));

        // Logging sets ticks the exercise automatically.
        mvc.perform(post("/track/chest/" + bench)
                        .param("date", day.toString())
                        .param("reps", "8")
                        .param("weight", "60"))
                .andExpect(flash().attribute("flash", containsString("Marked done")));
        assertThat(plans.progress(day)).containsExactly(2, 2);

        // Re-choosing chest keeps ticks of kept exercises, drops unticked ones, leaves triceps alone.
        mvc.perform(post("/today")
                .param("date", day.toString())
                .param("parts", "chest")
                .param("exerciseIds", String.valueOf(fly)));
        assertThat(plans.plannedIds(day)).containsExactlyInAnyOrder(fly, pushdown);
        assertThat(plans.progress(day)).containsExactly(1, 2);

        mvc.perform(post("/today/remove").param("date", day.toString()).param("exerciseId", String.valueOf(fly)));
        assertThat(plans.plannedIds(day)).containsExactly(pushdown);
        mvc.perform(post("/today/toggle")
                        .param("date", day.toString())
                        .param("exerciseId", String.valueOf(fly))
                        .param("completed", "true"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/today/clear").param("date", day.toString()));
        assertThat(plans.plannedIds(day)).isEmpty();
    }

    @Test
    void dietCaloriesAreWorkedOutFromFoodAndQuantity() throws Exception {
        mvc.perform(get("/diet/estimate").param("food", "Chicken breast").param("quantity", "200 g"))
                .andExpect(jsonPath("$.calories").value(240))
                .andExpect(jsonPath("$.complete").value(true));

        mvc.perform(post("/diet/plan")
                        .param("meal", "Snack")
                        .param("food", "Greek yogurt & honey")
                        .param("quantity", "Greek yogurt 200 g, honey 1 tbsp"))
                .andExpect(flash().attribute("flash", containsString("210 kcal")));
        var added = diet.plan().stream()
                .filter(item -> item.food().equals("Greek yogurt & honey"))
                .findFirst()
                .orElseThrow();
        assertThat(added.calories()).isEqualTo(210); // 146 + 64
        assertThat(added.protein()).isEqualTo(19.9);

        // Unknown food is not saved with 0 kcal.
        int before = diet.plan().size();
        mvc.perform(post("/diet/plan")
                        .param("meal", "Snack")
                        .param("food", "Mystery bar")
                        .param("quantity", ""))
                .andExpect(flash().attribute("flash", containsString("Couldn't work out")));
        assertThat(diet.plan()).hasSize(before);
        // ...unless the numbers are entered by hand.
        mvc.perform(post("/diet/plan")
                .param("meal", "Snack")
                .param("food", "Mystery bar")
                .param("manual", "true")
                .param("calories", "230")
                .param("protein", "20")
                .param("carbs", "22")
                .param("fat", "8"));
        assertThat(diet.plan().stream()
                        .filter(item -> item.food().equals("Mystery bar"))
                        .findFirst()
                        .orElseThrow()
                        .calories())
                .isEqualTo(230);

        // Editing only the meal keeps the plan's own numbers; changing the quantity recalculates.
        var banana = diet.plan().get(0);
        mvc.perform(post("/diet/plan/" + banana.id())
                .param("meal", "Early")
                .param("food", banana.food())
                .param("quantity", banana.quantity()));
        assertThat(diet.plan().get(0).calories()).isEqualTo(banana.calories());
        mvc.perform(post("/diet/plan/" + banana.id())
                .param("meal", "Early")
                .param("food", banana.food())
                .param("quantity", "Banana 240 g, water with 5 g creatine"));
        assertThat(diet.plan().get(0).calories()).isEqualTo(214);

        // Off-plan food on Diet Today.
        LocalDate day = LocalDate.of(2026, 2, 3);
        mvc.perform(post("/diet/extra")
                        .param("date", day.toString())
                        .param("meal", "Snack")
                        .param("food", "Eggs")
                        .param("quantity", "2"))
                .andExpect(flash().attribute("flash", containsString("143 kcal")));
        assertThat(diet.day(day).extras())
                .anyMatch(extra ->
                        extra.food().equals("Eggs") && extra.quantity().equals("2") && extra.calories() == 143);

        // Put the shared plan back the way the other tests expect it.
        diet.plan().stream()
                .filter(item -> item.food().equals("Mystery bar") || item.food().equals("Greek yogurt & honey"))
                .forEach(item -> diet.deleteItem(item.id()));
        diet.updateItem(
                banana.id(),
                new com.gymtracker.model.DietItemForm(
                        banana.meal(),
                        banana.food(),
                        banana.quantity(),
                        banana.calories(),
                        banana.protein(),
                        banana.carbs(),
                        banana.fat(),
                        true));
    }

    @Test
    void dietTodayTicksEachFoodAndAmountsCanChange() throws Exception {
        LocalDate day = LocalDate.of(2026, 4, 7);
        var breakfast = diet.plan().get(1); // eggs, olive oil, spinach, oats, maple syrup, whey
        var foods = diet.foods(breakfast);
        assertThat(foods).hasSize(6);
        assertThat(foods.stream().mapToInt(food -> food.calories()).sum()).isEqualTo(breakfast.calories());
        assertThat(foods.get(0).quantity()).isEqualTo("3 eggs (150 g)");

        // The page lists every food separately.
        mvc.perform(get("/diet").param("date", day.toString()))
                .andExpect(content().string(containsString("3 eggs (150 g)")))
                .andExpect(content().string(containsString("Whey 1 scoop")))
                .andExpect(content().string(containsString("+ Add food to this meal")));

        // Tick only the eggs and the oats.
        int eggs = foods.get(0).calories(), oats = foods.get(3).calories();
        mvc.perform(post("/diet/toggle")
                        .param("date", day.toString())
                        .param("itemId", "" + breakfast.id())
                        .param("component", "0")
                        .param("taken", "true"))
                .andExpect(jsonPath("$.consumedCalories").value(eggs));
        mvc.perform(post("/diet/toggle")
                        .param("date", day.toString())
                        .param("itemId", "" + breakfast.id())
                        .param("component", "3")
                        .param("taken", "true"))
                .andExpect(jsonPath("$.consumedCalories").value(eggs + oats));

        // Only 2 eggs today: recalculated, the plan is untouched.
        mvc.perform(post("/diet/food")
                        .param("date", day.toString())
                        .param("itemId", "" + breakfast.id())
                        .param("component", "0")
                        .param("quantity", "2 eggs"))
                .andExpect(flash().attribute("flash", containsString("Changed to 2 eggs")));
        var dietDay = diet.day(day);
        assertThat(dietDay.logged(foods.get(0)).calories()).isEqualTo(143);
        assertThat(dietDay.isChanged(foods.get(0))).isTrue();
        assertThat(dietDay.consumedCalories()).isEqualTo(143 + oats);
        assertThat(diet.plan().get(1).calories()).isEqualTo(breakfast.calories());
        mvc.perform(get("/diet").param("date", day.toString()))
                .andExpect(content().string(containsString("Changed today · planned 3 eggs (150 g)")));

        // Nonsense amount is refused; blank goes back to the plan.
        mvc.perform(post("/diet/food")
                        .param("date", day.toString())
                        .param("itemId", "" + breakfast.id())
                        .param("component", "0")
                        .param("quantity", "lots"))
                .andExpect(flash().attribute("flash", containsString("Couldn't work out")));
        mvc.perform(post("/diet/food")
                .param("date", day.toString())
                .param("itemId", "" + breakfast.id())
                .param("component", "0")
                .param("quantity", ""));
        assertThat(diet.day(day).consumedCalories()).isEqualTo(eggs + oats);

        // Something extra in that meal shows in the meal.
        mvc.perform(post("/diet/extra")
                .param("date", day.toString())
                .param("meal", breakfast.meal())
                .param("food", "Greek yogurt")
                .param("quantity", "100 g"));
        assertThat(diet.day(day).extrasFor(breakfast.meal()))
                .singleElement()
                .satisfies(extra -> assertThat(extra.calories()).isEqualTo(73));

        // Ticks saved the old way (whole item) still count, and can be split into foods.
        LocalDate old = LocalDate.of(2026, 4, 8);
        diet.insertLog(old, breakfast.id(), breakfast.meal(), breakfast.food(), breakfast.calories(), 1, 1, 1);
        assertThat(diet.day(old).isTaken(foods.get(5))).isTrue();
        diet.setFoodTaken(old, breakfast.id(), 5, false); // untick the whey only
        assertThat(diet.day(old).consumedCalories())
                .isEqualTo(breakfast.calories() - foods.get(5).calories());
    }

    @Test
    void dietHistoryShowsEachDaysTotal() throws Exception {
        LocalDate twoDaysAgo = LocalDate.now().minusDays(2),
                yesterday = LocalDate.now().minusDays(1);
        var plan = diet.plan();
        diet.setTaken(twoDaysAgo, plan.get(0).id(), true);
        diet.setTaken(twoDaysAgo, plan.get(1).id(), true);
        diet.addExtra(yesterday, "Snack", "Toast", "", 2300, 100, 300, 60);
        int day1 = plan.get(0).calories() + plan.get(1).calories();

        var totals = diet.totalsBetween(twoDaysAgo, yesterday);
        assertThat(totals).extracting(total -> total.calories()).contains(day1, 2300);

        mvc.perform(get("/diet/history").param("range", "7"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Calories per day")))
                .andExpect(content().string(containsString(String.format("%,d", 2300))))
                .andExpect(content().string(containsString(String.valueOf(day1))))
                .andExpect(content().string(containsString("Week by week")))
                .andExpect(content().string(containsString("class=\"table day-table\"")))
                .andExpect(content().string(containsString("/diet?date=" + yesterday)));
    }

    @Test
    void onlyTheBodyPartsYouPickAreSelected() throws Exception {
        String curl = workouts.exercises(BodyPart.BICEPS).get(0).name();
        String row = workouts.exercises(BodyPart.BACK).get(0).name();
        String bench = workouts.exercises(BodyPart.CHEST).get(0).name();
        // Biceps alone: no back exercises.
        mvc.perform(get("/track?parts=biceps"))
                .andExpect(content().string(containsString(curl)))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString(row))))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("auto-selected"))));
        // Any mix you choose, e.g. chest + biceps.
        mvc.perform(get("/track?parts=chest,biceps"))
                .andExpect(content().string(containsString(curl)))
                .andExpect(content().string(containsString(bench)))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString(row))))
                .andExpect(content().string(containsString("name=\"parts\" value=\"chest\"")))
                .andExpect(content().string(containsString("name=\"parts\" value=\"biceps\"")));
        // The old single-part link still works and selects only that part.
        mvc.perform(get("/track?part=chest"))
                .andExpect(content().string(containsString(bench)))
                .andExpect(content()
                        .string(org.hamcrest.Matchers.not(containsString(
                                workouts.exercises(BodyPart.TRICEPS).get(0).name()))));
    }

    @Test
    void exerciseCrud() throws Exception {
        mvc.perform(post("/workouts/glutes")
                        .param("name", "Sumo Deadlift")
                        .param("equipment", "Barbell")
                        .param("targetSets", "4")
                        .param("targetReps", "6-8"))
                .andExpect(status().is3xxRedirection());
        var added = workouts.exercises(BodyPart.GLUTES).stream()
                .filter(exercise -> exercise.name().equals("Sumo Deadlift"))
                .findFirst()
                .orElseThrow();

        mvc.perform(post("/workouts/glutes/" + added.id())
                        .param("name", "Sumo Deadlift (paused)")
                        .param("targetSets", "5")
                        .param("targetReps", "5"))
                .andExpect(status().is3xxRedirection());
        assertThat(workouts.exercise(BodyPart.GLUTES, added.id()).targetSets()).isEqualTo(5);

        mvc.perform(post("/workouts/glutes/" + added.id() + "/delete")).andExpect(status().is3xxRedirection());
        assertThat(workouts.exercises(BodyPart.GLUTES)).noneMatch(exercise -> exercise.id() == added.id());
    }

    @Test
    void logSetsAndSeeThemAsLastSession() throws Exception {
        int squat = workouts.exercises(BodyPart.LEGS).get(0).id();
        mvc.perform(post("/track/legs/" + squat)
                        .param("date", "2026-11-30")
                        .param("reps", "8", "8", "6")
                        .param("weight", "100", "100", "107.5")
                        .param("notes", "felt strong"))
                .andExpect(status().is3xxRedirection());

        var history = workouts.history(BodyPart.LEGS, squat);
        assertThat(history).hasSize(1);
        assertThat(history.get(0).sets()).hasSize(3);
        assertThat(history.get(0).topWeight()).isEqualTo(107.5);

        // Opening the exercise on a later day shows the previous session and pre-fills it.
        mvc.perform(get("/track/legs/" + squat + "?date=2026-12-02"))
                .andExpect(content().string(containsString("107.5 kg")))
                .andExpect(content().string(containsString("felt strong")))
                .andExpect(content().string(containsString("Pre-filled")));

        mvc.perform(get("/calendar?month=2026-11")).andExpect(content().string(containsString("Legs")));

        mvc.perform(post("/track/legs/" + squat + "/delete-session").param("date", "2026-11-30"));
        assertThat(workouts.history(BodyPart.LEGS, squat)).isEmpty();
    }

    @Test
    void dashboardShowsWhatWasTrainedToday() throws Exception {
        int curl = workouts.exercises(BodyPart.BICEPS).get(0).id();
        String today = LocalDate.now().toString();
        mvc.perform(post("/track/biceps/" + curl)
                        .param("date", today)
                        .param("reps", "10", "8")
                        .param("weight", "15", "17.5"))
                .andExpect(status().is3xxRedirection());
        try {
            mvc.perform(get("/"))
                    .andExpect(
                            content()
                                    .string(
                                            org.hamcrest.Matchers.matchesPattern(
                                                    "(?s).*<span>Biceps</span>\\s*<span class=\"part-sets\">2 sets</span>.*top 17.5 kg.*")))
                    .andExpect(content().string(containsString("This week")))
                    .andExpect(content().string(containsString("This month")))
                    .andExpect(content().string(containsString("Biceps ×1")))
                    .andExpect(content().string(org.hamcrest.Matchers.not(containsString("What are you training"))));
        } finally {
            mvc.perform(post("/track/biceps/" + curl + "/delete-session").param("date", today));
        }
    }

    @Test
    void leanBulkPlanIsLoaded() throws Exception {
        var day = diet.day(LocalDate.of(2026, 1, 5));
        assertThat(day.plannedCalories()).isEqualTo(2663);
        assertThat(day.plannedProtein()).isEqualTo(179);
        assertThat(day.plannedCarbs()).isEqualTo(334);
        assertThat(day.plannedFat()).isEqualTo(73);
        assertThat(workouts.exercises(BodyPart.CHEST)).hasSize(15);
        assertThat(workouts.exercises(BodyPart.SHOULDERS)).hasSize(16);
        mvc.perform(get("/"))
                .andExpect(content().string(containsString("Today&#39;s training")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Today&#39;s session"))));
        mvc.perform(get("/track")).andExpect(content().string(containsString("week-strip")));
    }

    @Autowired
    com.gymtracker.service.WeightService weightService;

    @Test
    void weeklyWeightLogging() throws Exception {
        for (int week = 0; week < 4; week++) {
            mvc.perform(post("/weight")
                            .param(
                                    "date",
                                    LocalDate.of(2026, 11, 2).plusWeeks(week).toString())
                            .param("weight", String.valueOf(71 + week * 0.25)))
                    .andExpect(status().is3xxRedirection());
        }
        // A second reading in the same Mon-Sun week replaces the first.
        mvc.perform(post("/weight").param("date", "2026-11-25").param("weight", "71.8"))
                .andExpect(flash().attribute("flash", containsString("replaced")));
        assertThat(weightService.weighIns()).hasSize(4);
        assertThat(weightService.weighIns().get(3).weight()).isEqualTo(71.8);
        mvc.perform(get("/weight"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("weight-chart")))
                .andExpect(content().string(containsString("71.8 kg")));
        mvc.perform(post("/weight/delete").param("date", "2026-11-25"));
        assertThat(weightService.weighIns()).hasSize(3);
        mvc.perform(get("/")).andExpect(content().string(containsString("Body weight")));
    }

    @Test
    void legDayRoutinesAreNormalExercises() throws Exception {
        var legs = workouts.exercises(BodyPart.LEGS);
        var glutes = workouts.exercises(BodyPart.GLUTES);
        // Legs A warm-ups open the Legs list, its stretches close it; Legs B lives under Glutes.
        assertThat(legs.get(0).name()).isEqualTo("Bike");
        assertThat(legs.get(0).equipment()).isEqualTo("Warm-up");
        assertThat(legs).extracting(exercise -> exercise.name()).contains("Knee-to-wall ankle rocks", "Couch stretch");
        assertThat(legs.get(legs.size() - 1).equipment()).isEqualTo("Stretch");
        assertThat(glutes)
                .extracting(exercise -> exercise.name())
                .contains("90/90 hip switches", "Pigeon stretch", "Barbell Hip Thrust");
        var couch = legs.stream()
                .filter(exercise -> exercise.name().equals("Couch stretch"))
                .findFirst()
                .orElseThrow();
        assertThat(couch.targetSets()).isEqualTo(2);
        assertThat(couch.targetReps()).isEqualTo("60 s / side");
        mvc.perform(get("/legday")).andExpect(status().isNotFound());
    }

    @Test
    void calendarOpensTodaysWorkoutForToday() throws Exception {
        LocalDate today = LocalDate.now();
        mvc.perform(get("/day/" + today)).andExpect(redirectedUrl("/today"));
        mvc.perform(get("/day/" + today.minusDays(1))).andExpect(status().isOk());
        mvc.perform(get("/calendar"))
                .andExpect(content().string(containsString("href=\"/today\"")))
                .andExpect(content().string(containsString("href=\"/day/" + today.minusDays(1) + "\"")));
    }

    @Test
    void dietTicksAddUpCalories() throws Exception {
        LocalDate date = LocalDate.of(2026, 10, 10);
        var plan = diet.plan();
        mvc.perform(post("/diet/toggle")
                        .param("date", date.toString())
                        .param("itemId", String.valueOf(plan.get(0).id()))
                        .param("taken", "true"))
                .andExpect(jsonPath("$.consumedCalories").value(plan.get(0).calories()));
        mvc.perform(post("/diet/toggle")
                        .param("date", date.toString())
                        .param("itemId", String.valueOf(plan.get(1).id()))
                        .param("taken", "true"))
                .andExpect(jsonPath("$.consumedCalories")
                        .value(plan.get(0).calories() + plan.get(1).calories()));
        mvc.perform(post("/diet/extra")
                .param("date", date.toString())
                .param("food", "Protein bar")
                .param("manual", "true")
                .param("calories", "200")
                .param("carbs", "20"));
        assertThat(diet.day(date).consumedCarbs())
                .isEqualTo(plan.get(0).carbs() + plan.get(1).carbs() + 20);
        assertThat(diet.day(date).consumedCalories())
                .isEqualTo(plan.get(0).calories() + plan.get(1).calories() + 200);

        mvc.perform(post("/diet/toggle")
                        .param("date", date.toString())
                        .param("itemId", String.valueOf(plan.get(0).id()))
                        .param("taken", "false"))
                .andExpect(jsonPath("$.consumedCalories").value(plan.get(1).calories() + 200));
    }
}
