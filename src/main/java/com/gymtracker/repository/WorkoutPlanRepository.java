package com.gymtracker.repository;

import com.gymtracker.entity.WorkoutPlanEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface WorkoutPlanRepository extends JpaRepository<WorkoutPlanEntity, Integer> {

    @Query("select p from WorkoutPlanEntity p join fetch p.exercise where p.planDate = :date order by p.position, p.id")
    List<WorkoutPlanEntity> findForDate(LocalDate date);

    Optional<WorkoutPlanEntity> findByPlanDateAndExerciseId(LocalDate planDate, Integer exerciseId);

    boolean existsByPlanDateAndExerciseId(LocalDate planDate, Integer exerciseId);

    @Query("select coalesce(max(p.position), 0) from WorkoutPlanEntity p where p.planDate = :date")
    int maxPosition(LocalDate date);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from WorkoutPlanEntity p where p.planDate = :date and p.exercise.id = :exerciseId")
    int deleteEntry(LocalDate date, Integer exerciseId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from WorkoutPlanEntity p where p.planDate = :date")
    int deleteDay(LocalDate date);
}
