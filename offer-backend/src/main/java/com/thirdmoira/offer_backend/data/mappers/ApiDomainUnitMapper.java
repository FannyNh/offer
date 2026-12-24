package com.thirdmoira.offer_backend.data.mappers;

import com.thirdmoira.offer_backend.api.rest.ApiUnit;
import com.thirdmoira.offer_backend.domain.models.Unit;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface ApiDomainUnitMapper {
    ApiUnit toApi(Unit unit);
}
