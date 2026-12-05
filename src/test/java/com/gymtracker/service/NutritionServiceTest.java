package com.gymtracker.service;

import com.gymtracker.model.DietItem;
import com.gymtracker.seed.SeedData;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class NutritionServiceTest {

    private final NutritionService n = new NutritionService();

    @Test
    void reproducesTheLeanBulkPlanFromItsQuantities() {
        for (DietItem item : SeedData.dietPlan()) {
            NutritionService.Estimate e = n.estimate(item.food(), item.quantity());
            System.out.printf("%-40s plan %4d kcal  calc %4d kcal  P %5.1f/%5.1f  %s%n", item.food(), item.calories(),
                    e.calories(), e.protein(), item.protein(), e.unknown());
            assertThat(e.unknown()).as(item.food()).isEmpty();
            assertThat((double) e.calories()).as(item.food() + " kcal").isCloseTo(item.calories(), within(item.calories() * 0.08 + 10));
            assertThat(e.protein()).as(item.food() + " protein").isCloseTo(item.protein(), within(item.protein() * 0.12 + 2));
        }
    }

    @Test
    void foodNameWithJustAnAmount() {
        var chicken = n.estimate("Chicken breast", "200 g");
        assertThat(chicken.calories()).isEqualTo(240);
        assertThat(chicken.protein()).isEqualTo(45.0);

        assertThat(n.estimate("Eggs", "3").calories()).isEqualTo(215);           // 3 × 50 g
        assertThat(n.estimate("Whey", "1 scoop").calories()).isEqualTo(114);     // 30 g
        assertThat(n.estimate("Brown bread", "2 slices").calories()).isEqualTo(148);
        assertThat(n.estimate("Milk", "250 ml").calories()).isEqualTo(153);
        assertThat(n.estimate("Peanut butter", "1 tbsp").calories()).isEqualTo(94);
        assertThat(n.estimate("Rice", "0.5 kg").calories()).isEqualTo(1800);
    }

    @Test
    void foodNameAloneUsesOnePiece() {
        assertThat(n.estimate("Banana", "").calories()).isEqualTo(107);
        assertThat(n.estimate("2 bananas", null).calories()).isEqualTo(214);
        assertThat(n.estimate("Protein bar", "").calories()).isEqualTo(210);
    }

    @Test
    void cookedWeightsUseCookedValues() {
        assertThat(n.estimate("Rice", "200 g cooked").calories()).isEqualTo(260);
        assertThat(n.estimate("Cooked rice", "200 g").calories()).isEqualTo(260);
        assertThat(n.estimate("Rice", "100 g").calories()).isEqualTo(360);
        assertThat(n.estimate("Grilled chicken", "150 g").calories()).isEqualTo(248);
    }

    @Test
    void listsAndBracketedGrams() {
        var e = n.estimate("Toast", "brown bread 2 slices (60 g) + peanut butter 20 g and banana 1");
        assertThat(e.unknown()).isEmpty();
        assertThat(e.lines()).hasSize(3);
        assertThat(e.calories()).isEqualTo(148 + 118 + 107);
    }

    @Test
    void partsWithoutAFoodNameUseTheFoodName() {
        var e = n.estimate("Oats", "60 g + milk 200 ml + 1 banana");
        assertThat(e.unknown()).isEmpty();
        assertThat(e.calories()).isEqualTo(227 + 122 + 107);
    }

    @Test
    void unknownPartsAreReported() {
        var e = n.estimate("Shake", "whey 1 scoop, unicorn dust 10 g");
        assertThat(e.complete()).isFalse();
        assertThat(e.unknown()).containsExactly("unicorn dust 10 g");
        assertThat(e.calories()).isEqualTo(114);
        assertThat(n.estimate("Rice", "2").complete()).isFalse(); // a count of rice means nothing
        assertThat(n.estimate("Mystery bar", "").complete()).isFalse();
        assertThat(n.estimate("Dragonfruit smoothie", "300 ml").unknown()).containsExactly("Dragonfruit smoothie 300 ml");
    }
}
