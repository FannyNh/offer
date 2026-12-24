package com.thirdmoira.offer_backend.domain;

import com.thirdmoira.offer_backend.data.UnitRepository;
import com.thirdmoira.offer_backend.data.exceptions.InvalidUnitException;
import com.thirdmoira.offer_backend.domain.models.Unit;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UnitServiceTest {
    private final UnitRepository repository = mock(UnitRepository.class);
    private final UnitService service = new UnitService(repository);

    @Test
    void optionalUnitMustExistWhenProvided() {
        Unit unit = new Unit();
        unit.setId(8L);
        when(repository.findById(8L)).thenReturn(Optional.of(unit));
        when(repository.findById(9L)).thenReturn(Optional.empty());
        assertNull(service.validateUnit(null));
        assertEquals(8L, service.validateUnit(8L));
        assertThrows(InvalidUnitException.class, () -> service.validateUnit(9L));
        assertThrows(InvalidUnitException.class, () -> service.getUnit(null));
    }

    @Test
    void createsTrimmedUnitsAndRejectsBlankInput() {
        Unit unit = new Unit();
        unit.setLabel("Hour");
        when(repository.createOrGetByCode("hour", "Hour")).thenReturn(unit);
        assertSame(unit, service.create(" hour ", " Hour "));
        assertThrows(InvalidUnitException.class, () -> service.create(null, "Hour"));
        assertThrows(InvalidUnitException.class, () -> service.create("hour", " \t"));
        verify(repository, times(1)).createOrGetByCode(any(), any());
    }

    @Test
    void reusesExistingCodeAndRejectsConflictingLabel() {
        Unit existing = new Unit();
        existing.setCode("hour");
        existing.setLabel("Hour");
        when(repository.createOrGetByCode("hour", "Hour")).thenReturn(existing);
        when(repository.createOrGetByCode("hour", "Day")).thenReturn(existing);
        assertSame(existing, service.create("hour", "Hour"));
        assertThrows(InvalidUnitException.class, () -> service.create("hour", "Day"));
        verify(repository, never()).create(any(), any());
    }

    @Test
    void listsAvailableUnits() {
        Unit unit = new Unit();
        when(repository.getAll()).thenReturn(List.of(unit));
        assertEquals(List.of(unit), service.getUnits());
    }
}
