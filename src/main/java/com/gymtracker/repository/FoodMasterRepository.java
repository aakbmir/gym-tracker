package com.gymtracker.repository;

import com.gymtracker.entity.FoodMasterEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FoodMasterRepository extends JpaRepository<FoodMasterEntity, Integer> {

    Optional<FoodMasterEntity> findByFoodKey(String foodKey);
}
