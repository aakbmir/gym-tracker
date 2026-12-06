package com.gymtracker.repository;

import com.gymtracker.entity.DietLogEntity;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface DietLogRepository extends JpaRepository<DietLogEntity, Integer> {

    /** Everything eaten on one day, added up. */
    record DayTotal(LocalDate date, Long calories, Double protein, Double carbs, Double fat, Long foods) {}

    List<DietLogEntity> findByLogDateOrderByIdAsc(LocalDate logDate);

    List<DietLogEntity> findByItemId(Integer itemId);

    /** When a meal is renamed: food logged in it keeps showing under it. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update DietLogEntity l set l.meal = :newMeal where l.meal = :oldMeal")
    int renameMeal(String oldMeal, String newMeal);

    Optional<DietLogEntity> findFirstByOrderByLogDateAsc();

    @Query(
            """
            select new com.gymtracker.repository.DietLogRepository$DayTotal(
                l.logDate, sum(l.calories), sum(l.protein), sum(l.carbs), sum(l.fat), count(l))
            from DietLogEntity l where l.logDate between :from and :to group by l.logDate order by l.logDate""")
    List<DayTotal> totalsBetween(LocalDate from, LocalDate to);

    /** Before a plan item is deleted: its logged foods stay in the history as off-plan food. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update DietLogEntity l set l.itemId = null where l.itemId = :itemId")
    int detachItem(Integer itemId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from DietLogEntity l where l.logDate = :date and l.itemId = :itemId and l.component = :component")
    int deleteFood(LocalDate date, Integer itemId, Integer component);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from DietLogEntity l where l.logDate = :date and l.itemId = :itemId and l.component is null")
    int deleteWholeItem(LocalDate date, Integer itemId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from DietLogEntity l where l.id = :id and l.logDate = :date")
    int deleteEntry(Integer id, LocalDate date);
}
