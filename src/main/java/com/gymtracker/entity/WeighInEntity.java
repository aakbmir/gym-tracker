package com.gymtracker.entity;

import com.gymtracker.model.WeighIn;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/** One weekly body-weight reading (table weigh_in). */
@Entity
@Table(name = "weigh_in")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WeighInEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "weigh_date", nullable = false, unique = true)
    private LocalDate weighDate;

    @Column(nullable = false, columnDefinition = "numeric(6,2)")
    private double weight;

    @Builder.Default
    @Column(nullable = false, length = 500)
    private String notes = "";

    public WeighIn toRecord() {
        return new WeighIn(weighDate, weight, notes);
    }
}
