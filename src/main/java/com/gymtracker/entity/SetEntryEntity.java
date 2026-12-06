package com.gymtracker.entity;

import com.gymtracker.model.SetEntry;
import jakarta.persistence.*;
import java.time.LocalDate;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/** One performed set (table exercise_sets). */
@Entity
@Table(
        name = "exercise_sets",
        indexes = {
            @Index(name = "idx_exercise_sets_exercise_date", columnList = "exercise_id, workout_date"),
            @Index(name = "idx_exercise_sets_date", columnList = "workout_date")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SetEntryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "exercise_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE) // deleting an exercise deletes its logged sets
    private ExerciseEntity exercise;

    @Column(name = "workout_date", nullable = false)
    private LocalDate workoutDate;

    @Column(name = "set_number", nullable = false)
    private int setNumber;

    @Column(nullable = false)
    private int reps;

    @Column(nullable = false, columnDefinition = "numeric(7,2)")
    private double weight;

    @Builder.Default
    @Column(nullable = false, length = 500)
    private String notes = "";

    public SetEntry toRecord() {
        return new SetEntry(workoutDate, exercise.getId(), exercise.getName(), setNumber, reps, weight, notes);
    }
}
