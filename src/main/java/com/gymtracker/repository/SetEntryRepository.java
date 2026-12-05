package com.gymtracker.repository;

import com.gymtracker.entity.SetEntryEntity;
import com.gymtracker.model.BodyPart;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface SetEntryRepository extends JpaRepository<SetEntryEntity, Integer> {

    /** A body part trained on a date. */
    record DatePart(LocalDate date, BodyPart part) {}

    /** The last date a body part was trained. */
    record PartDate(BodyPart part, LocalDate date) {}

    @Query("select s from SetEntryEntity s join fetch s.exercise e where e.id = :exerciseId and e.bodyPart = :part")
    List<SetEntryEntity> findForExercise(Integer exerciseId, BodyPart part);

    @Query("select s from SetEntryEntity s join fetch s.exercise e where e.bodyPart = :part")
    List<SetEntryEntity> findForBodyPart(BodyPart part);

    @Query(
            """
            select s from SetEntryEntity s join fetch s.exercise e
            where s.workoutDate = :date order by e.position, e.id, s.setNumber""")
    List<SetEntryEntity> findForDate(LocalDate date);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from SetEntryEntity s where s.exercise.id = :exerciseId and s.workoutDate = :date")
    int deleteSession(Integer exerciseId, LocalDate date);

    @Query(
            """
            select distinct new com.gymtracker.repository.SetEntryRepository$DatePart(s.workoutDate, e.bodyPart)
            from SetEntryEntity s join s.exercise e where s.workoutDate between :from and :to""")
    List<DatePart> trainedParts(LocalDate from, LocalDate to);

    @Query(
            """
            select new com.gymtracker.repository.SetEntryRepository$PartDate(e.bodyPart, max(s.workoutDate))
            from SetEntryEntity s join s.exercise e group by e.bodyPart""")
    List<PartDate> lastTrainedByPart();

    long countByWorkoutDateBetween(LocalDate from, LocalDate to);
}
