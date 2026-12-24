package com.thirdmoira.offer_backend.data.mappers;

import com.thirdmoira.offer_backend.data.entities.UnitEntity;
import com.thirdmoira.offer_backend.domain.models.Unit;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface EntityDomainUnitMapper {
    Unit toDomain(UnitEntity entity);
    UnitEntity toEntity(Long id, String code, String label);
}
