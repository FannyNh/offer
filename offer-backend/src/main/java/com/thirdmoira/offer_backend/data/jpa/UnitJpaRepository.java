package com.thirdmoira.offer_backend.data.jpa;

import com.thirdmoira.offer_backend.data.entities.UnitEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UnitJpaRepository extends JpaRepository<UnitEntity, Long> {
    Optional<UnitEntity> findByCode(String code);
}
