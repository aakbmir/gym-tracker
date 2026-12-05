package com.gymtracker.repository;

import com.gymtracker.entity.WeighInEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;

public interface WeighInRepository extends JpaRepository<WeighInEntity, Integer> {

    List<WeighInEntity> findAllByOrderByWeighDateAsc();

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from WeighInEntity w where w.weighDate between :from and :to")
    int deleteBetween(LocalDate from, LocalDate to);
}
