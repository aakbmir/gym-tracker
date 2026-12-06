package com.gymtracker.repository;

import com.gymtracker.entity.FoodMasterEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FoodMasterRepository extends JpaRepository<FoodMasterEntity, Integer> {

    Optional<FoodMasterEntity> findByFoodKey(String foodKey);

    @Query("select f.foodKey from FoodMasterEntity f")
    java.util.List<String> findAllKeys();
}
