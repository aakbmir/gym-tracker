package com.gymtracker.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/** An exercise picked for a day's workout, with its done tick (table workout_plan). */
@Entity
@Table(
        name = "workout_plan",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "workout_plan_plan_date_exercise_id_key",
                        columnNames = {"plan_date", "exercise_id"}),
        indexes = @Index(name = "idx_workout_plan_date", columnList = "plan_date"))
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
    @OnDelete(action = OnDeleteAction.CASCADE)
    private ExerciseEntity exercise;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private boolean completed;
}
