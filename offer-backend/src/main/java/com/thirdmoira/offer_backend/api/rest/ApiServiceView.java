package com.thirdmoira.offer_backend.api.rest;

import lombok.Data;

@Data
public class ApiServiceView {
    Long serviceId;
    Long categoryId;
    String categoryName;
    Long taxId;
    Long unitId;
    String title;
    String description;
}
