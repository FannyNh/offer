package com.thirdmoira.offer_backend.api;

import com.thirdmoira.offer_backend.api.rest.ApiCreateOrUpdateServiceRequest;
import com.thirdmoira.offer_backend.api.rest.ApiDefaultTaxRequest;
import com.thirdmoira.offer_backend.api.rest.ApiServiceCategoryUpdateRequest;
import com.thirdmoira.offer_backend.api.rest.ApiServiceCategoryView;
import com.thirdmoira.offer_backend.api.rest.ApiServiceView;
import com.thirdmoira.offer_backend.api.rest.ApiTaxe;
import com.thirdmoira.offer_backend.api.rest.ApiTaxeRequest;
import com.thirdmoira.offer_backend.api.rest.ApiUnit;
import com.thirdmoira.offer_backend.api.rest.ApiUnitRequest;
import com.thirdmoira.offer_backend.api.security.AuthenticatedUser;
import com.thirdmoira.offer_backend.data.mappers.ApiDomainTaxeMapper;
import com.thirdmoira.offer_backend.data.mappers.ApiDomainUnitMapper;
import com.thirdmoira.offer_backend.domain.ServiceService;
import com.thirdmoira.offer_backend.domain.TaxeService;
import com.thirdmoira.offer_backend.domain.UnitService;
import com.thirdmoira.offer_backend.domain.UserService;
import com.thirdmoira.offer_backend.domain.models.Service;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/services")
@Slf4j
public class ServiceController {
    @Autowired
    private ServiceService serviceService;
    @Autowired
    private UserService userService;
    @Autowired
    private TaxeService taxeService;
    @Autowired
    private UnitService unitService;
    @Autowired
    private ApiDomainTaxeMapper apiDomainTaxeMapper;
    @Autowired
    private ApiDomainUnitMapper apiDomainUnitMapper;

    @GetMapping(value = "/taxes", produces = "application/json")
    public List<ApiTaxe> getTaxes() {
        Long userId = AuthenticatedUser.id(userService);
        return taxeService.getTaxesForUser(userId).stream().map(apiDomainTaxeMapper::toApi).toList();
    }

    @PostMapping(value = "/taxes", consumes = "application/json", produces = "application/json")
    public ApiTaxe createTax(@Valid @RequestBody ApiTaxeRequest request) {
        Long userId = AuthenticatedUser.id(userService);
        return apiDomainTaxeMapper.toApi(taxeService.create(userId, request.getName(), request.getRate()));
    }

    @PutMapping(value = "/taxes/{taxId}", consumes = "application/json", produces = "application/json")
    public ApiTaxe updateTax(@PathVariable Long taxId, @Valid @RequestBody ApiTaxeRequest request) {
        Long userId = AuthenticatedUser.id(userService);
        return apiDomainTaxeMapper.toApi(taxeService.update(userId, taxId, request.getName(), request.getRate()));
    }

    @GetMapping(value = "/units", produces = "application/json")
    public List<ApiUnit> getUnits() {
        AuthenticatedUser.id(userService);
        return unitService.getUnits().stream().map(apiDomainUnitMapper::toApi).toList();
    }

    @PostMapping(value = "/units", consumes = "application/json", produces = "application/json")
    public ApiUnit createUnit(@Valid @RequestBody ApiUnitRequest request) {
        AuthenticatedUser.id(userService);
        return apiDomainUnitMapper.toApi(unitService.create(request.getCode(), request.getLabel()));
    }

    @GetMapping(value = "/default-tax", produces = "application/json")
    public ApiDefaultTaxRequest getDefaultTax() {
        Long userId = AuthenticatedUser.id(userService);
        ApiDefaultTaxRequest response = new ApiDefaultTaxRequest();
        response.setTaxId(userService.getDefaultTaxId(userId));
        return response;
    }

    @PutMapping(value = "/default-tax", consumes = "application/json", produces = "application/json")
    public ApiDefaultTaxRequest setDefaultTax(@Valid @RequestBody ApiDefaultTaxRequest request) {
        Long userId = AuthenticatedUser.id(userService);
        userService.setDefaultTaxId(userId, request.getTaxId());
        return request;
    }

    @GetMapping(produces = "application/json")
    public List<ApiServiceView> getServices() {
        return serviceService.getServicesForUser(AuthenticatedUser.id(userService))
                .stream().map(this::toApiServiceView).toList();
    }

    @PostMapping(consumes = "application/json", produces = "application/json")
    public ApiServiceView createService(@Valid @RequestBody ApiCreateOrUpdateServiceRequest request) {
        Long userId = AuthenticatedUser.id(userService);
        Service service = serviceService.create(
                userId,
                request.getCategoryId(),
                request.getTaxId(),
                request.getUnitId(),
                request.getTitle(),
                request.getDescription()
        );
        return toApiServiceView(service);
    }

    @PutMapping(value = "/{serviceId}", consumes = "application/json", produces = "application/json")
    public ApiServiceView updateService(@PathVariable Long serviceId,
                                        @Valid @RequestBody ApiCreateOrUpdateServiceRequest request) {
        Long userId = AuthenticatedUser.id(userService);
        Service service = serviceService.update(
                userId,
                serviceId,
                request.getCategoryId(),
                request.getTaxId(),
                request.getUnitId(),
                request.getTitle(),
                request.getDescription()
        );
        return toApiServiceView(service);
    }

    @DeleteMapping(value = "/{serviceId}")
    public void deleteService(@PathVariable Long serviceId) {
        Long userId = AuthenticatedUser.id(userService);
        serviceService.delete(userId, serviceId);
    }

    @PatchMapping(value = "/{serviceId}/category", consumes = "application/json", produces = "application/json")
    public ApiServiceCategoryView updateServiceCategory(@PathVariable Long serviceId,
                                                        @Valid @RequestBody ApiServiceCategoryUpdateRequest request) {
        Long userId = AuthenticatedUser.id(userService);
        Service service = serviceService.updateCategory(userId, serviceId, request.getCategoryId());
        return toApiServiceCategoryView(service);
    }

    private ApiServiceView toApiServiceView(Service service) {
        ApiServiceView response = new ApiServiceView();
        response.setServiceId(service.getId());
        response.setCategoryId(service.getCategoryId());
        response.setCategoryName(service.getCategoryName());
        response.setTaxId(service.getTaxId());
        response.setUnitId(service.getUnitId());
        response.setTitle(service.getTitle());
        response.setDescription(service.getDescription());
        return response;
    }

    private ApiServiceCategoryView toApiServiceCategoryView(Service service) {
        ApiServiceCategoryView response = new ApiServiceCategoryView();
        response.setServiceId(service.getId());
        response.setCategoryId(service.getCategoryId());
        response.setCategoryName(service.getCategoryName());
        return response;
    }
}
