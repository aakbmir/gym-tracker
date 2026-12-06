package com.gymtracker.repository;

import com.gymtracker.entity.ExcludedFoodEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExcludedFoodRepository extends JpaRepository<ExcludedFoodEntity, Integer> {

    Optional<ExcludedFoodEntity> findByName(String name);

    List<ExcludedFoodEntity> findAllByOrderByLastSeenDesc();
}
