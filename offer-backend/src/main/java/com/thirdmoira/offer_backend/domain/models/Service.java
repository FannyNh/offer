package com.thirdmoira.offer_backend.domain.models;

import lombok.Data;

@Data
public class Service {
    Long id;
    Long userId;
    Long categoryId;
    String categoryName;
    Long taxId;
    Long unitId;
    String title;
    String description;
}
