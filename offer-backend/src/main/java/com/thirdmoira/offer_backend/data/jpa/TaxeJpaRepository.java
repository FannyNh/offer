package com.thirdmoira.offer_backend.data.jpa;

import com.thirdmoira.offer_backend.data.entities.TaxeEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TaxeJpaRepository extends JpaRepository<TaxeEntity, Long> {
    List<TaxeEntity> findAllByUserUserId(Long userId);

    Optional<TaxeEntity> findByIdAndUserUserId(Long id, Long userId);
}
