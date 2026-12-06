package com.gymtracker.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.*;

/** A food that was eaten but could not be found in food_master (table excluded_foods), kept for review. */
@Entity
@Table(
        name = "excluded_foods",
        uniqueConstraints = @UniqueConstraint(name = "excluded_foods_name_key", columnNames = "name"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExcludedFoodEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    /** The food words that were not recognised, lower case ("dragonfruit stew"). */
    @Column(nullable = false, length = 200)
    private String name;

    /** The last full text it was written as ("Dragonfruit stew 200 g"). */
    @Column(name = "last_text", nullable = false, length = 500)
    private String lastText;

    @Builder.Default
    @Column(name = "times_searched", nullable = false)
    private int timesSearched = 1;

    @Column(name = "first_seen", nullable = false)
    private LocalDateTime firstSeen;

    @Column(name = "last_seen", nullable = false)
    private LocalDateTime lastSeen;
}
