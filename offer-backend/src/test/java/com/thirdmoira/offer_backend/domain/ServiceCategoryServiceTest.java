package com.thirdmoira.offer_backend.domain;

import com.thirdmoira.offer_backend.data.ServiceCategoryRepository;
import com.thirdmoira.offer_backend.data.entities.ServiceCategoryEntity;
import com.thirdmoira.offer_backend.data.exceptions.InvalidServiceCategoryException;
import com.thirdmoira.offer_backend.data.exceptions.ServiceCategoryNotFoundException;
import com.thirdmoira.offer_backend.domain.models.ServiceCategory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ServiceCategoryServiceTest {

    @InjectMocks
    private ServiceCategoryService serviceCategoryService;

    @Mock
    private ServiceCategoryRepository serviceCategoryRepository;

    @Test
    void should_return_categories_for_user() {
        ServiceCategory category = new ServiceCategory();
        category.setId(3L);
        category.setName("Consulting");

        when(serviceCategoryRepository.getByUserId(9L)).thenReturn(List.of(category));

        List<ServiceCategory> result = serviceCategoryService.getCategoriesForUser(9L);

        assertEquals(1, result.size());
        assertEquals("Consulting", result.get(0).getName());
        verify(serviceCategoryRepository).getByUserId(9L);
    }

    @Test
    void should_return_empty_categories_when_repository_has_no_data() {
        when(serviceCategoryRepository.getByUserId(11L)).thenReturn(List.of());

        List<ServiceCategory> result = serviceCategoryService.getCategoriesForUser(11L);

        assertTrue(result.isEmpty());
        verify(serviceCategoryRepository).getByUserId(11L);
    }

    @Test
    void createsWithTrimmedNameForOwner() {
        ServiceCategory saved = new ServiceCategory();
        when(serviceCategoryRepository.create(7L, "Design")).thenReturn(saved);
        assertSame(saved, serviceCategoryService.create(7L, " \tDesign \n"));
    }

    @Test
    void rejectsMissingOrBlankNames() {
        for (String name : new String[]{null, "", " \t\n", "\u2003"}) {
            assertThrows(InvalidServiceCategoryException.class, () -> serviceCategoryService.create(7L, name));
        }
        verifyNoInteractions(serviceCategoryRepository);
    }

    @Test
    void retrievesAndUpdatesOnlyOwnedCategories() {
        ServiceCategoryEntity entity = new ServiceCategoryEntity();
        entity.setId(5L);
        ServiceCategory result = new ServiceCategory();
        when(serviceCategoryRepository.findEntityByIdAndUserId(5L, 7L)).thenReturn(Optional.of(entity));
        when(serviceCategoryRepository.toDomain(entity)).thenReturn(result);
        when(serviceCategoryRepository.save(entity)).thenReturn(result);
        assertSame(result, serviceCategoryService.getCategory(7L, 5L));
        assertSame(result, serviceCategoryService.update(7L, 5L, " New name "));
        assertEquals("New name", entity.getName());
        assertThrows(InvalidServiceCategoryException.class, () -> serviceCategoryService.update(7L, 5L, " "));
    }

    @Test
    void rejectsUnknownOrForeignCategoriesForAllOperations() {
        when(serviceCategoryRepository.findEntityByIdAndUserId(5L, 8L)).thenReturn(Optional.empty());
        assertThrows(ServiceCategoryNotFoundException.class, () -> serviceCategoryService.getCategory(8L, 5L));
        assertThrows(ServiceCategoryNotFoundException.class, () -> serviceCategoryService.update(8L, 5L, "New"));
        assertThrows(ServiceCategoryNotFoundException.class, () -> serviceCategoryService.delete(8L, 5L));
        verify(serviceCategoryRepository, never()).deleteAndFlush(any());
        verify(serviceCategoryRepository, never()).save(any());
    }

    @Test
    void deletesOwnedCategoryAndFlushes() {
        ServiceCategoryEntity entity = new ServiceCategoryEntity();
        when(serviceCategoryRepository.findEntityByIdAndUserId(5L, 7L)).thenReturn(Optional.of(entity));
        serviceCategoryService.delete(7L, 5L);
        verify(serviceCategoryRepository).deleteAndFlush(entity);
    }
}
