package com.thirdmoira.offer_backend.domain;

import com.thirdmoira.offer_backend.data.TaxeRepository;
import com.thirdmoira.offer_backend.data.exceptions.InvalidTaxException;
import com.thirdmoira.offer_backend.domain.models.Taxe;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class TaxeService {
    private static final BigDecimal MAX_RATE = new BigDecimal("999.99");
    private final TaxeRepository repository;

    public TaxeService(TaxeRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<Taxe> getTaxesForUser(Long userId) {
        requireUser(userId);
        return repository.getByUserId(userId);
    }

    @Transactional(readOnly = true)
    public Taxe getTax(Long userId, Long taxId) {
        requireIds(userId, taxId);
        return repository.findByIdAndUserId(taxId, userId)
                .orElseThrow(() -> new InvalidTaxException("Tax not found"));
    }

    @Transactional(readOnly = true)
    public Long requireTax(Long userId, Long taxId) {
        return getTax(userId, taxId).getId();
    }

    @Transactional
    public Taxe create(Long userId, String name, BigDecimal rate) {
        requireUser(userId);
        validateRate(rate);
        return repository.create(userId, name, rate);
    }

    @Transactional
    public Taxe update(Long userId, Long taxId, String name, BigDecimal rate) {
        requireIds(userId, taxId);
        validateRate(rate);
        return repository.update(userId, taxId, name, rate)
                .orElseThrow(() -> new InvalidTaxException("Tax not found"));
    }

    private void requireUser(Long userId) {
        if (userId == null) {
            throw new InvalidTaxException("Tax owner is required");
        }
    }

    private void requireIds(Long userId, Long taxId) {
        requireUser(userId);
        if (taxId == null) {
            throw new InvalidTaxException("Tax is required");
        }
    }

    private void validateRate(BigDecimal rate) {
        if (rate == null || rate.signum() < 0 || rate.scale() > 2 || rate.compareTo(MAX_RATE) > 0) {
            throw new InvalidTaxException("Tax rate must be non-negative and fit NUMERIC(5,2)");
        }
    }
}
