package com.thirdmoira.offer_backend.data.jpa;

import com.thirdmoira.offer_backend.data.entities.UserDefaultTaxEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserDefaultTaxJpaRepository extends JpaRepository<UserDefaultTaxEntity, Long> {
}
