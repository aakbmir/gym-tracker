package com.gymtracker.entity;

import com.gymtracker.model.SetEntry;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/** One performed set (table set_entry). */
@Entity
@Table(name = "set_entry")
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
