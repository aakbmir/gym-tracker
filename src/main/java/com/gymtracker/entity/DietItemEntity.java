package com.gymtracker.entity;

import com.gymtracker.model.DietItem;
import jakarta.persistence.*;
import lombok.*;

/** One food of the diet plan (table diet_items), in a meal with an approximate time. Macros in grams. */
@Entity
@Table(name = "diet_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DietItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 100)
    private String meal;

    /** Approximate time of the meal, e.g. "7:30 – 8:00 am" (same for every food of the meal). */
    @Builder.Default
    @Column(name = "meal_time", nullable = false, length = 50, columnDefinition = "varchar(50) default ''")
    private String mealTime = "";

    @Column(nullable = false, length = 200)
    private String food;

    @Builder.Default
    @Column(nullable = false, length = 500)
    private String quantity = "";

    @Column(nullable = false)
    private int calories;

    @Column(nullable = false, columnDefinition = "numeric(7,1)")
    private double protein;

    @Column(nullable = false, columnDefinition = "numeric(7,1)")
    private double carbs;

    @Column(nullable = false, columnDefinition = "numeric(7,1)")
    private double fat;

    @Column(nullable = false)
    private int position;

    public DietItem toRecord() {
        return new DietItem(id, meal, mealTime, food, quantity, calories, protein, carbs, fat);
    }
}
