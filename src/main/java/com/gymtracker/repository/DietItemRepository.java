package com.gymtracker.repository;

import com.gymtracker.entity.DietItemEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface DietItemRepository extends JpaRepository<DietItemEntity, Integer> {

    List<DietItemEntity> findAllByOrderByPositionAscIdAsc();

    @Query("select coalesce(max(i.position), 0) from DietItemEntity i")
    int maxPosition();

    List<DietItemEntity> findByMeal(String meal);
}
