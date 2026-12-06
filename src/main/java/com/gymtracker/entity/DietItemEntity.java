package com.gymtracker.entity;

import com.gymtracker.model.DietItem;
import jakarta.persistence.*;
import lombok.*;

/** One item of the diet plan (table diet_items). Macros in grams. */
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
        return new DietItem(id, meal, food, quantity, calories, protein, carbs, fat);
    }
}
