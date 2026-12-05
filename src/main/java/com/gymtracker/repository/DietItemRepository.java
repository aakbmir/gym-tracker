package com.gymtracker.repository;

import com.gymtracker.entity.DietItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface DietItemRepository extends JpaRepository<DietItemEntity, Integer> {

    List<DietItemEntity> findAllByOrderByPositionAscIdAsc();

    @Query("select coalesce(max(i.position), 0) from DietItemEntity i")
    int maxPosition();
}
