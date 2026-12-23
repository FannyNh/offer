package com.thirdmoira.offer_backend.api;

import com.thirdmoira.offer_backend.api.rest.ApiServiceCategoryList;
import com.thirdmoira.offer_backend.api.rest.ApiServiceCategory;
import com.thirdmoira.offer_backend.api.rest.ApiServiceCategoryRequest;
import com.thirdmoira.offer_backend.api.security.AuthenticatedUser;
import com.thirdmoira.offer_backend.data.exceptions.InvalidServiceCategoryException;
import com.thirdmoira.offer_backend.data.mappers.ApiDomainServiceCategoryMapper;
import com.thirdmoira.offer_backend.domain.ServiceCategoryService;
import com.thirdmoira.offer_backend.domain.UserService;
import com.thirdmoira.offer_backend.domain.models.ServiceCategory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/service-categories")
@Slf4j
public class ServiceCategoryController {
    @Autowired
    private ServiceCategoryService serviceCategoryService;
    @Autowired
    private ApiDomainServiceCategoryMapper apiDomainServiceCategoryMapper;
    @Autowired
    private UserService userService;

    @GetMapping(produces = "application/json")
    public ApiServiceCategoryList getServiceCategories() {
        Long userId = AuthenticatedUser.id(userService);
        List<ServiceCategory> categories = serviceCategoryService.getCategoriesForUser(userId);
        ApiServiceCategoryList response = new ApiServiceCategoryList();
        response.setCategories(categories.stream().map(apiDomainServiceCategoryMapper::toApi).toList());
        return response;
    }

    @GetMapping(value = "/{id}", produces = "application/json")
    public ApiServiceCategory getServiceCategory(@PathVariable Long id) {
        return apiDomainServiceCategoryMapper.toApi(serviceCategoryService.getCategory(AuthenticatedUser.id(userService), id));
    }

    @PostMapping(consumes = "application/json", produces = "application/json")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiServiceCategory createServiceCategory(@RequestBody ApiServiceCategoryRequest request) {
        return apiDomainServiceCategoryMapper.toApi(serviceCategoryService.create(
                AuthenticatedUser.id(userService), categoryName(request)));
    }

    @PutMapping(value = "/{id}", consumes = "application/json", produces = "application/json")
    public ApiServiceCategory updateServiceCategory(@PathVariable Long id, @RequestBody ApiServiceCategoryRequest request) {
        return apiDomainServiceCategoryMapper.toApi(serviceCategoryService.update(
                AuthenticatedUser.id(userService), id, categoryName(request)));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteServiceCategory(@PathVariable Long id) {
        serviceCategoryService.delete(AuthenticatedUser.id(userService), id);
    }

    private String categoryName(ApiServiceCategoryRequest request) {
        if (request == null) {
            throw new InvalidServiceCategoryException("Category name is required");
        }
        return request.getName();
    }
}
