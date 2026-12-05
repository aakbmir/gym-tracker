package com.gymtracker.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/** An exercise picked for a day's workout, with its done tick (table workout_plan). */
@Entity
@Table(name = "workout_plan")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkoutPlanEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "plan_date", nullable = false)
    private LocalDate planDate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "exercise_id", nullable = false)
    private ExerciseEntity exercise;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private boolean completed;
}
