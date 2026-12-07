package com.gymtracker.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class NutritionServiceTest {

    /** The food_master rows these tests use (key;names;kcal;protein;carbs;fat;units;cooked key;category). */
    private static final String FOODS =
            """
            banana;banana;89;1.1;22.8;0.3;piece=120;;Fruits
            egg;egg|whole egg|boiled egg|scrambled egg|omelette;143;12.6;0.7;9.5;piece=50;;Eggs and dairy
            whey;whey|whey protein|protein powder|protein shake;380;78;8;5;scoop=30;;Supplements
            milk;milk|whole milk|full cream milk;61;3.2;4.8;3.3;cup=244;;Eggs and dairy
            cheese;cheese|cheddar|cheddar cheese;403;24.9;1.3;33.1;slice=20;;Eggs and dairy
            butter;butter;717;0.9;0.1;81.1;tbsp=14|tsp=5;;Eggs and dairy
            oats;oat|rolled oat|oatmeal|porridge oat|quick oat;379;13.2;67.7;6.5;cup=80|tbsp=5;;Grains, bread and cereals
            rice;rice|basmati|basmati rice|white rice|jasmine rice;360;7.5;79;0.6;cup=185;rice_cooked;Grains, bread and cereals
            rice_cooked;cooked rice|steamed rice|boiled rice;130;2.7;28.2;0.3;cup=158;;Grains, bread and cereals
            bread_brown;brown bread|wholemeal bread|whole wheat bread|wholegrain bread|multigrain bread;247;12.9;41.3;3.4;slice=30|piece=30;;Grains, bread and cereals
            bread_white;bread|white bread|toast|sourdough;265;9;49;3.2;slice=30|piece=30;;Grains, bread and cereals
            chicken_breast;chicken breast|chicken|chicken fillet|skinless chicken breast;120;22.5;0;2.6;piece=170;chicken_breast_cooked;Meat, fish and tofu
            chicken_breast_cooked;cooked chicken breast|grilled chicken|grilled chicken breast|cooked chicken|roast chicken;165;31;0;3.6;piece=120;;Meat, fish and tofu
            beef;beef|steak|beef steak|sirloin|ribeye|rib eye|tenderloin|fillet steak;158;20.9;0;7.7;piece=200;beef_cooked;Meat, fish and tofu
            beef_cooked;cooked steak|grilled steak|cooked beef|beef steak cooked;250;26;0;16;piece=180;;Meat, fish and tofu
            lamb;lamb|mutton;282;16.6;0;23.4;piece=150;;Meat, fish and tofu
            peanut_butter;peanut butter|pb;588;25;20;50;tbsp=16|tsp=5;;Nuts and seeds
            peanut;peanut;567;25.8;16.1;49.2;;;Nuts and seeds
            protein_bar;protein bar;350;30;35;10;piece=60;;Supplements
            cola;cola|coke|soft drink|soda;42;0;10.6;0;cup=330;;Drinks
            burger;burger|hamburger|beef burger;250;13;24;11;piece=220;;Dishes
            cheeseburger;cheeseburger|cheese burger;265;14;22;13;piece=230;;Dishes
            pizza;pizza|margherita|margherita pizza|cheese pizza;266;11;33;10;slice=107|piece=107;;Dishes
            fries;fries|french fries|chips|potato wedge;312;3.4;41;15;piece=117|cup=60;;Dishes
            kebab;kebab|doner|doner kebab|gyro;215;13;18;10;piece=300;;Dishes
            seekh_kebab;seekh kebab|shish kebab|chicken tikka|tikka;180;22;3;9;piece=40;;Dishes
            biryani;biryani|chicken biryani|mutton biryani|biriyani;170;8;22;6;piece=350;;Dishes
            mac_cheese;mac and cheese|mac n cheese|macaroni cheese;164;6.5;19;7;piece=200;;Dishes
            milkshake;milkshake|shake;112;3.4;18;3;cup=240|piece=350;;Dishes
            lamb_chop;lamb chop|lamb cutlet|pirzola|kuzu pirzola;294;24.5;0;21.4;piece=70;;Meat and poultry
            cevapi;cevapi|cevapcici;250;17;3;19;piece=25;;Bosnian and Balkan
            chicken_fries;chicken fries;290;14;19;17;piece=10;;American
            mcdonalds_big_mac;mcdonalds big mac|mcdonald's big mac|mcd big mac|big mac;257.1;11.9;20.5;15.1;piece=219;;Fast food chains
            chicken_seekh_kebab;chicken seekh kebab|chicken seekh kabab|chicken seekh kabob;195;24;8;8;piece=60;;Kebabs and grills
            large_fries;large fries|large french fries|large chips;312;3.4;41;15;piece=150;;Fast food
            """;

    private final NutritionService nutrition = new NutritionService();

    NutritionServiceTest() {
        nutrition.use(FOODS.lines()
                .map(line -> Arrays.copyOf(line.split(";", -1), 9))
                .map(columns -> NutritionService.food(
                        columns[0],
                        columns[1],
                        Double.parseDouble(columns[2]),
                        Double.parseDouble(columns[3]),
                        Double.parseDouble(columns[4]),
                        Double.parseDouble(columns[5]),
                        columns[6],
                        columns[7],
                        columns[8]))
                .toList());
    }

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
