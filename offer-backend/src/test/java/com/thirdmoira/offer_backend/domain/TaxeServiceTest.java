package com.thirdmoira.offer_backend.domain;

import com.thirdmoira.offer_backend.data.TaxeRepository;
import com.thirdmoira.offer_backend.data.exceptions.InvalidTaxException;
import com.thirdmoira.offer_backend.domain.models.Taxe;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaxeServiceTest {
    @Mock private TaxeRepository repository;
    @InjectMocks private TaxeService service;

    @Test
    void createsListsAndUpdatesForOwner() {
        BigDecimal rate = new BigDecimal("20.00");
        Taxe tax = new Taxe();
        tax.setId(5L);
        when(repository.create(7L, "VAT", rate)).thenReturn(tax);
        when(repository.getByUserId(7L)).thenReturn(List.of(tax));
        when(repository.update(7L, 5L, null, rate)).thenReturn(Optional.of(tax));

        assertSame(tax, service.create(7L, "VAT", rate));
        assertEquals(List.of(tax), service.getTaxesForUser(7L));
        assertSame(tax, service.update(7L, 5L, null, rate));
    }

    @Test
    void requiresExistingOwnedTax() {
        Taxe tax = new Taxe();
        tax.setId(5L);
        when(repository.findByIdAndUserId(5L, 7L)).thenReturn(Optional.of(tax));
        when(repository.findByIdAndUserId(5L, 8L)).thenReturn(Optional.empty());
        when(repository.update(8L, 5L, "VAT", BigDecimal.ZERO)).thenReturn(Optional.empty());

        assertEquals(5L, service.requireTax(7L, 5L));
        assertSame(tax, service.getTax(7L, 5L));
        assertThrows(InvalidTaxException.class, () -> service.requireTax(8L, 5L));
        assertThrows(InvalidTaxException.class, () -> service.getTax(8L, 5L));
        assertThrows(InvalidTaxException.class, () -> service.update(8L, 5L, "VAT", BigDecimal.ZERO));
    }

    @Test
    void rejectsMissingOwnerOrTaxWithoutQueryingRepository() {
        assertThrows(InvalidTaxException.class, () -> service.requireTax(null, 5L));
        assertThrows(InvalidTaxException.class, () -> service.requireTax(7L, null));
        assertThrows(InvalidTaxException.class, () -> service.getTaxesForUser(null));
        assertThrows(InvalidTaxException.class, () -> service.create(null, null, BigDecimal.ZERO));
        assertThrows(InvalidTaxException.class, () -> service.update(7L, null, null, BigDecimal.ZERO));
        verifyNoInteractions(repository);
    }

    @Test
    void validatesNumericPrecisionAndScaleWithoutRounding() {
        for (BigDecimal invalid : new BigDecimal[]{null, new BigDecimal("1000.00"),
                new BigDecimal("-1"), new BigDecimal("-1000"), new BigDecimal("1.234")}) {
            assertThrows(InvalidTaxException.class, () -> service.create(7L, null, invalid));
            assertThrows(InvalidTaxException.class, () -> service.update(7L, 5L, null, invalid));
        }
        verifyNoInteractions(repository);

        for (BigDecimal valid : new BigDecimal[]{new BigDecimal("999.99"), BigDecimal.ZERO}) {
            service.create(7L, null, valid);
            verify(repository).create(7L, null, valid);
        }
    }
}
