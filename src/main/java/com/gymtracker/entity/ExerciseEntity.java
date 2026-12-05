package com.gymtracker.entity;

import com.gymtracker.model.BodyPart;
import com.gymtracker.model.Exercise;
import jakarta.persistence.*;
import lombok.*;

/** An exercise in a body part's library (table exercise). */
@Entity
@Table(name = "exercise", indexes = @Index(name = "idx_exercise_part", columnList = "body_part, position"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExerciseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Enumerated(EnumType.STRING)
    @Column(name = "body_part", nullable = false, length = 20)
    private BodyPart bodyPart;

    @Column(nullable = false, length = 200)
    private String name;

    @Builder.Default
    @Column(nullable = false, length = 100)
    private String equipment = "";

    @Builder.Default
    @Column(name = "target_sets", nullable = false)
    private int targetSets = 3;

    @Builder.Default
    @Column(name = "target_reps", nullable = false, length = 50)
    private String targetReps = "";

    @Builder.Default
    @Column(nullable = false, length = 500)
    private String notes = "";

    @Column(nullable = false)
    private int position;

    public Exercise toRecord() {
        return new Exercise(id, name, equipment, targetSets, targetReps, notes);
    }
}
