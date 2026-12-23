package com.thirdmoira.offer_backend.domain;

import com.thirdmoira.offer_backend.data.ServiceCategoryRepository;
import com.thirdmoira.offer_backend.data.entities.ServiceCategoryEntity;
import com.thirdmoira.offer_backend.data.exceptions.InvalidServiceCategoryException;
import com.thirdmoira.offer_backend.data.exceptions.ServiceCategoryNotFoundException;
import com.thirdmoira.offer_backend.domain.models.ServiceCategory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ServiceCategoryService {
    @Autowired
    private ServiceCategoryRepository serviceCategoryRepository;

    @Transactional(readOnly = true)
    public List<ServiceCategory> getCategoriesForUser(Long userId) {
        return serviceCategoryRepository.getByUserId(userId);
    }

    @Transactional(readOnly = true)
    public ServiceCategory getCategory(Long userId, Long id) {
        return serviceCategoryRepository.toDomain(findOwnedCategory(userId, id));
    }

    @Transactional
    public ServiceCategory create(Long userId, String name) {
        return serviceCategoryRepository.create(userId, validName(name));
    }

    @Transactional
    public ServiceCategory update(Long userId, Long id, String name) {
        ServiceCategoryEntity category = findOwnedCategory(userId, id);
        category.setName(validName(name));
        return serviceCategoryRepository.save(category);
    }

    @Transactional
    public void delete(Long userId, Long id) {
        serviceCategoryRepository.deleteAndFlush(findOwnedCategory(userId, id));
    }

    private ServiceCategoryEntity findOwnedCategory(Long userId, Long id) {
        return serviceCategoryRepository.findEntityByIdAndUserId(id, userId)
                .orElseThrow(() -> new ServiceCategoryNotFoundException("Service category not found"));
    }

    private String validName(String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidServiceCategoryException("Category name is required");
        }
        return name.strip();
    }
}
