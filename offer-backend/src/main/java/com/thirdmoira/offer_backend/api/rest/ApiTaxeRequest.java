package com.thirdmoira.offer_backend.api.rest;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ApiTaxeRequest {
    private String name;

    @NotNull
    @Digits(integer = 3, fraction = 2)
    private BigDecimal rate;
}
