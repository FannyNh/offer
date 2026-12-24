package com.thirdmoira.offer_backend.api.rest;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ApiCreateOrUpdateServiceRequest {
    Long categoryId;
    @NotNull
    Long taxId;
    Long unitId;
    String title;
    String description;
}
