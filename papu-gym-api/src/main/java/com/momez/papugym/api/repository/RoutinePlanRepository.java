package com.momez.papugym.api.repository;

import com.momez.papugym.api.entity.RoutinePlan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RoutinePlanRepository extends JpaRepository<RoutinePlan, Long> {

    Optional<RoutinePlan> findByActiveTrue();
}
