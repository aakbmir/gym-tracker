package com.gymtracker.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NutritionServiceTest {

    private final NutritionService nutrition = new NutritionService();

    @Test
    void foodNameWithJustAnAmount() {
        var chicken = nutrition.estimate("Chicken breast", "200 g");
        assertThat(chicken.calories()).isEqualTo(240);
        assertThat(chicken.protein()).isEqualTo(45.0);

        assertThat(nutrition.estimate("Eggs", "3").calories()).isEqualTo(215); // 3 × 50 g
        assertThat(nutrition.estimate("Whey", "1 scoop").calories()).isEqualTo(114); // 30 g
        assertThat(nutrition.estimate("Brown bread", "2 slices").calories()).isEqualTo(148);
        assertThat(nutrition.estimate("Milk", "250 ml").calories()).isEqualTo(153);
        assertThat(nutrition.estimate("Peanut butter", "1 tbsp").calories()).isEqualTo(94);
        assertThat(nutrition.estimate("Rice", "0.5 kg").calories()).isEqualTo(1800);
    }

    @Test
    void foodNameAloneUsesOnePiece() {
        assertThat(nutrition.estimate("Banana", "").calories()).isEqualTo(107);
        assertThat(nutrition.estimate("2 bananas", null).calories()).isEqualTo(214);
        assertThat(nutrition.estimate("Protein bar", "").calories()).isEqualTo(210);
    }

    @Test
    void cookedWeightsUseCookedValues() {
        assertThat(nutrition.estimate("Rice", "200 g cooked").calories()).isEqualTo(260);
        assertThat(nutrition.estimate("Cooked rice", "200 g").calories()).isEqualTo(260);
        assertThat(nutrition.estimate("Rice", "100 g").calories()).isEqualTo(360);
        assertThat(nutrition.estimate("Grilled chicken", "150 g").calories()).isEqualTo(248);
    }

    @Test
    void listsAndBracketedGrams() {
        var estimate = nutrition.estimate("Toast", "brown bread 2 slices (60 g) + peanut butter 20 g and banana 1");
        assertThat(estimate.unknown()).isEmpty();
        assertThat(estimate.lines()).hasSize(3);
        assertThat(estimate.calories()).isEqualTo(148 + 118 + 107);
    }

    @Test
    void partsWithoutAFoodNameUseTheFoodName() {
        var estimate = nutrition.estimate("Oats", "60 g + milk 200 ml + 1 banana");
        assertThat(estimate.unknown()).isEmpty();
        assertThat(estimate.calories()).isEqualTo(227 + 122 + 107);
    }

    @Test
    void unknownPartsAreReported() {
        var estimate = nutrition.estimate("Shake", "whey 1 scoop, unicorn dust 10 g");
        assertThat(estimate.complete()).isFalse();
        assertThat(estimate.unknown()).containsExactly("unicorn dust 10 g");
        assertThat(estimate.calories()).isEqualTo(114);
        assertThat(nutrition.estimate("Rice", "2").complete()).isFalse(); // a count of rice means nothing
        assertThat(nutrition.estimate("Mystery bar", "").complete()).isFalse();
        assertThat(nutrition.estimate("Snozzberry fizz", "300 ml").unknown()).containsExactly("Snozzberry fizz 300 ml");
    }

    @Test
    void dishesWithoutAnAmountUseOneServing() {
        assertThat(nutrition.estimate("Burger", "").calories()).isEqualTo(550);
        assertThat(nutrition.estimate("Steak", "").calories()).isEqualTo(316); // 200 g raw
        assertThat(nutrition.estimate("Chicken biryani", "1 plate").calories()).isEqualTo(595);
        assertThat(nutrition.estimate("Pizza", "2 slices").calories()).isEqualTo(569);
        assertThat(nutrition.estimate("Grilled steak", "200 g").calories()).isEqualTo(500);
    }

    @Test
    void andSplitsOnlyWhenEveryPieceIsAFood() {
        assertThat(nutrition.estimate("Cheeseburger and fries", "").lines()).hasSize(2);
        assertThat(nutrition.estimate("Mac and cheese", "").lines())
                .singleElement()
                .satisfies(line -> assertThat(line.food()).isEqualToIgnoringCase("mac and cheese"));
        assertThat(nutrition.estimate("Oats", "60 g and milk 200 ml").calories())
                .isEqualTo(227 + 122);
    }

    @Test
    void worldFoodsAndFastFood() {
        assertThat(nutrition.estimate("Lamb chops", "3").calories()).isEqualTo(617); // 3 × 70 g
        assertThat(nutrition.estimate("McDonald's Big Mac", "").calories()).isEqualTo(563);
        assertThat(nutrition.estimate("Chicken seekh kebab", "2").calories()).isEqualTo(234);
        assertThat(nutrition.estimate("Ćevapi", "10").calories()).isEqualTo(625);
        assertThat(nutrition.estimate("Coke", "1 can").calories()).isEqualTo(139);
        assertThat(nutrition.estimate("Large fries", "").calories()).isEqualTo(468);
        assertThat(nutrition.estimate("9 chicken fries", "").complete()).isTrue();
        assertThat(nutrition.foods()).hasSizeGreaterThan(3000);
    }

    @Test
    void searchFindsFoodsByAnyName() {
        assertThat(nutrition.search("big mac", 5)).first().satisfies(food -> assertThat(food.name())
                .containsIgnoringCase("big mac"));
        assertThat(nutrition.search("lamb chop", 5))
                .extracting(NutritionService.Food::key)
                .contains("lamb_chop");
        assertThat(nutrition.search("zzzz", 5)).isEmpty();
    }

    @Test
    void foodWordsDropTheAmount() {
        assertThat(NutritionService.foodWords("Snozzberry fizz 300 ml (cold)")).isEqualTo("snozzberry fizz");
        assertThat(NutritionService.foodWords("2 pieces of Grandma's pie")).isEqualTo("grandma's pie");
    }
}
