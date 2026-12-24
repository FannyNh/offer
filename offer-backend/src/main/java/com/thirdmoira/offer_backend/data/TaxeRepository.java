package com.thirdmoira.offer_backend.data;

import com.thirdmoira.offer_backend.data.jpa.TaxeJpaRepository;
import com.thirdmoira.offer_backend.data.mappers.EntityDomainTaxeMapper;
import com.thirdmoira.offer_backend.domain.models.Taxe;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Component
public class TaxeRepository {
    private final TaxeJpaRepository jpaRepository;
    private final EntityDomainTaxeMapper mapper;

    public TaxeRepository(TaxeJpaRepository jpaRepository, EntityDomainTaxeMapper mapper) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    public List<Taxe> getByUserId(Long userId) {
        return jpaRepository.findAllByUserUserId(userId).stream().map(mapper::toDomain).toList();
    }

    public Optional<Taxe> findByIdAndUserId(Long id, Long userId) {
        return jpaRepository.findByIdAndUserUserId(id, userId).map(mapper::toDomain);
    }

    public Taxe create(Long userId, String name, BigDecimal rate) {
        return mapper.toDomain(jpaRepository.save(mapper.toEntity(null, userId, name, rate)));
    }

    public Optional<Taxe> update(Long userId, Long id, String name, BigDecimal rate) {
        return jpaRepository.findByIdAndUserUserId(id, userId).map(entity -> {
            entity.setName(name);
            entity.setRate(rate);
            return mapper.toDomain(jpaRepository.save(entity));
        });
    }
}
