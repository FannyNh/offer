package com.thirdmoira.offer_backend.domain;

import com.thirdmoira.offer_backend.data.UnitRepository;
import com.thirdmoira.offer_backend.data.exceptions.InvalidUnitException;
import com.thirdmoira.offer_backend.domain.models.Unit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UnitService {
    private final UnitRepository repository;

    public UnitService(UnitRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<Unit> getUnits() {
        return repository.getAll();
    }

    @Transactional(readOnly = true)
    public Unit getUnit(Long unitId) {
        if (unitId == null) {
            throw new InvalidUnitException("Unit is required");
        }
        return repository.findById(unitId)
                .orElseThrow(() -> new InvalidUnitException("Unit not found"));
    }

    @Transactional(readOnly = true)
    public Long validateUnit(Long unitId) {
        return unitId == null ? null : getUnit(unitId).getId();
    }

    @Transactional
    public Unit create(String code, String label) {
        String validCode = requiredText(code, "Unit code");
        String validLabel = requiredText(label, "Unit label");
        Unit unit = repository.createOrGetByCode(validCode, validLabel);
        if (!validLabel.equals(unit.getLabel())) {
            throw new InvalidUnitException("Unit code already exists with a different label");
        }
        return unit;
    }

    private String requiredText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new InvalidUnitException(field + " is required");
        }
        return value.strip();
    }
}
