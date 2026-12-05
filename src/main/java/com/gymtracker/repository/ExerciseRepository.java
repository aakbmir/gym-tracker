package com.gymtracker.repository;

import com.gymtracker.entity.ExerciseEntity;
import com.gymtracker.model.BodyPart;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ExerciseRepository extends JpaRepository<ExerciseEntity, Integer> {

    List<ExerciseEntity> findByBodyPartOrderByPositionAscIdAsc(BodyPart bodyPart);

    Optional<ExerciseEntity> findByIdAndBodyPart(Integer id, BodyPart bodyPart);

    @Query("select coalesce(max(e.position), 0) from ExerciseEntity e where e.bodyPart = :part")
    int maxPosition(BodyPart part);
}
