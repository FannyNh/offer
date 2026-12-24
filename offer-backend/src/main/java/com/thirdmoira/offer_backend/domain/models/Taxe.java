package com.thirdmoira.offer_backend.domain.models;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class Taxe {
    private Long id;
    private Long userId;
    private String name;
    private BigDecimal rate;
}
