package com.thirdmoira.offer_backend.api.rest;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ApiUnitRequest {
    @NotBlank
    private String code;

    @NotBlank
    private String label;
}
