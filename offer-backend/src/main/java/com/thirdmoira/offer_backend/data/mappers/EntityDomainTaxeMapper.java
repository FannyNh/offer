package com.thirdmoira.offer_backend.data.mappers;

import com.thirdmoira.offer_backend.data.entities.TaxeEntity;
import com.thirdmoira.offer_backend.data.entities.UserEntity;
import com.thirdmoira.offer_backend.domain.models.Taxe;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.math.BigDecimal;

@Mapper(componentModel = "spring")
public interface EntityDomainTaxeMapper {
    @Mapping(source = "user.userId", target = "userId")
    Taxe toDomain(TaxeEntity entity);

    @Mapping(target = "user", expression = "java(mapUser(userId))")
    TaxeEntity toEntity(Long id, Long userId, String name, BigDecimal rate);

    default UserEntity mapUser(Long userId) {
        if (userId == null) return null;
        UserEntity user = new UserEntity();
        user.setUserId(userId);
        return user;
    }
}
