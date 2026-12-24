package com.thirdmoira.offer_backend.api.rest;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ApiTaxe {
    private Long id;
    private String name;
    private BigDecimal rate;
}
