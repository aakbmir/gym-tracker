package com.gymtracker.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.*;

/**
 * One food the calorie calculator knows (table food_master), values per 100 g. Seeded from {@code nutrition/foods.csv};
 * foods added in the app have source "user".
 */
@Entity
@Table(
        name = "food_master",
        uniqueConstraints = @UniqueConstraint(name = "food_master_food_key_key", columnNames = "food_key"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FoodMasterEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "food_key", nullable = false, length = 120)
    private String foodKey;

    /** Display name. */
    @Column(nullable = false, length = 200)
    private String name;

    /** Every name it is recognised by, "|" separated (the display name first). */
    @Column(nullable = false, length = 2000)
    private String aliases;

    @Builder.Default
    @Column(nullable = false, length = 100)
    private String category = "Other";

    @Column(nullable = false, columnDefinition = "numeric(7,1)")
    private double kcal;

    @Column(nullable = false, columnDefinition = "numeric(6,1)")
    private double protein;

    @Column(nullable = false, columnDefinition = "numeric(6,1)")
    private double carbs;

    @Column(nullable = false, columnDefinition = "numeric(6,1)")
    private double fat;

    /** Household units in grams, e.g. "piece=120|cup=150". */
    @Builder.Default
    @Column(nullable = false, length = 300)
    private String units = "";

    /** Key of the cooked version (rice → rice_cooked), if any. */
    @Column(name = "cooked_key", length = 120)
    private String cookedKey;

    @Builder.Default
    @Column(nullable = false, length = 20)
    private String source = "seed";

    @Column(name = "created_at")
    private LocalDateTime createdAt;
}
