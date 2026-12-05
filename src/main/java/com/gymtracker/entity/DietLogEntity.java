package com.gymtracker.entity;

import com.gymtracker.model.DietLogEntry;
import jakarta.persistence.*;
import java.time.LocalDate;
import lombok.*;

/**
 * A food eaten on a day (table diet_log). {@code itemId} is the plan item (null for food added that day),
 * {@code component} which food of it (null = the whole item, older logs). Values are copied so plan edits keep history.
 */
@Entity
@Table(name = "diet_log", indexes = @Index(name = "idx_diet_log_date", columnList = "log_date"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DietLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "log_date", nullable = false)
    private LocalDate logDate;

    @Column(name = "item_id")
    private Integer itemId;

    private Integer component;

    @Column(nullable = false, length = 100)
    private String meal;

    @Column(nullable = false, length = 200)
    private String food;

    @Builder.Default
    @Column(nullable = false, length = 300)
    private String quantity = "";

    @Column(nullable = false)
    private int calories;

    @Column(nullable = false, columnDefinition = "numeric(7,1)")
    private double protein;

    @Column(nullable = false, columnDefinition = "numeric(7,1)")
    private double carbs;

    @Column(nullable = false, columnDefinition = "numeric(7,1)")
    private double fat;

    public DietLogEntry toRecord() {
        return new DietLogEntry(id, logDate, itemId, component, meal, food, quantity, calories, protein, carbs, fat);
    }
}
