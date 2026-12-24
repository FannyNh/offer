package com.thirdmoira.offer_backend.data.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

@Data
@Entity
@Table(name = "users")
public class UserDefaultTaxEntity {
    @Id
    @Column(name = "id")
    private Long userId;

    @Column(name = "default_tax_id")
    private Long defaultTaxId;
}
