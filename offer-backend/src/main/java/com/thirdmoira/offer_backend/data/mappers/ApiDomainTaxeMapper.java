package com.thirdmoira.offer_backend.data.mappers;

import com.thirdmoira.offer_backend.api.rest.ApiTaxe;
import com.thirdmoira.offer_backend.domain.models.Taxe;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface ApiDomainTaxeMapper {
    ApiTaxe toApi(Taxe taxe);
}
