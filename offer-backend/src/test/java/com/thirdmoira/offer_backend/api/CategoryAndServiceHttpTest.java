package com.thirdmoira.offer_backend.api;

import com.thirdmoira.offer_backend.data.ServiceCategoryRepository;
import com.thirdmoira.offer_backend.data.ServiceRepository;
import com.thirdmoira.offer_backend.data.entities.ServiceCategoryEntity;
import com.thirdmoira.offer_backend.data.entities.ServiceEntity;
import com.thirdmoira.offer_backend.data.exceptions.GlobalExceptionHandler;
import com.thirdmoira.offer_backend.data.exceptions.ServiceCategoryInUseException;
import com.thirdmoira.offer_backend.data.mappers.ApiDomainServiceCategoryMapper;
import com.thirdmoira.offer_backend.domain.ServiceCategoryService;
import com.thirdmoira.offer_backend.domain.ServiceService;
import com.thirdmoira.offer_backend.domain.TaxeService;
import com.thirdmoira.offer_backend.domain.UnitService;
import com.thirdmoira.offer_backend.domain.UserService;
import com.thirdmoira.offer_backend.domain.models.Service;
import com.thirdmoira.offer_backend.domain.models.ServiceCategory;
import com.thirdmoira.offer_backend.domain.models.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CategoryAndServiceHttpTest {
    private MockMvc mvc;
    private final UserService users = mock(UserService.class);
    private final ServiceCategoryRepository categoryRepository = mock(ServiceCategoryRepository.class);
    private final ServiceRepository serviceRepository = mock(ServiceRepository.class);
    private final TaxeService taxes = mock(TaxeService.class);
    private final UnitService units = mock(UnitService.class);

    @BeforeEach
    void setUp() {
        ServiceCategoryService categories = new ServiceCategoryService();
        ReflectionTestUtils.setField(categories, "serviceCategoryRepository", categoryRepository);
        ServiceService services = new ServiceService();
        ReflectionTestUtils.setField(services, "serviceRepository", serviceRepository);
        ReflectionTestUtils.setField(services, "serviceCategoryRepository", categoryRepository);
        ReflectionTestUtils.setField(services, "taxeService", taxes);
        ReflectionTestUtils.setField(services, "unitService", units);
        ServiceCategoryController categoryController = new ServiceCategoryController();
        ReflectionTestUtils.setField(categoryController, "userService", users);
        ReflectionTestUtils.setField(categoryController, "serviceCategoryService", categories);
        ReflectionTestUtils.setField(categoryController, "apiDomainServiceCategoryMapper",
                Mappers.getMapper(ApiDomainServiceCategoryMapper.class));
        ServiceController serviceController = new ServiceController();
        ReflectionTestUtils.setField(serviceController, "userService", users);
        ReflectionTestUtils.setField(serviceController, "serviceService", services);
        mvc = MockMvcBuilders.standaloneSetup(categoryController, serviceController)
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("uid-1", null, "ROLE_USER"));
        User user = new User();
        user.setUserId(1L);
        when(users.getUserByUid("uid-1")).thenReturn(user);
        when(taxes.requireTax(1L, 10L)).thenReturn(10L);
        when(units.validateUnit(null)).thenReturn(null);
        when(units.validateUnit(7L)).thenReturn(7L);
    }

    @Test
    void categoryHttpCrudAndValidation() throws Exception {
        authenticate();
        ServiceCategory model = new ServiceCategory();
        model.setId(3L);
        model.setName("Design");
        ServiceCategoryEntity entity = new ServiceCategoryEntity();
        entity.setId(3L);
        when(categoryRepository.getByUserId(1L)).thenReturn(List.of(model));
        when(categoryRepository.create(1L, "Design")).thenReturn(model);
        when(categoryRepository.findEntityByIdAndUserId(3L, 1L)).thenReturn(Optional.of(entity));
        when(categoryRepository.toDomain(entity)).thenReturn(model);
        when(categoryRepository.save(entity)).thenAnswer(invocation -> {
            model.setName(entity.getName());
            return model;
        });

        mvc.perform(get("/api/service-categories")).andExpect(status().isOk())
                .andExpect(jsonPath("$.categories[0].id").value(3));
        mvc.perform(post("/api/service-categories").contentType("application/json").content("{\"name\":\" Design \"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.name").value("Design"));
        mvc.perform(get("/api/service-categories/3")).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(3));
        mvc.perform(put("/api/service-categories/3").contentType("application/json").content("{\"name\":\" New \"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("New"));
        mvc.perform(put("/api/service-categories/3").contentType("application/json").content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Category name is required"));
        mvc.perform(post("/api/service-categories").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/service-categories").contentType("application/json").content("null"))
                .andExpect(status().isBadRequest());
        mvc.perform(delete("/api/service-categories/3")).andExpect(status().isNoContent());
        verify(categoryRepository).deleteAndFlush(entity);
    }

    @Test
    void categoriesReturnNotFoundOrConflictWithoutExposingForeignOwnership() throws Exception {
        authenticate();
        ServiceCategoryEntity entity = new ServiceCategoryEntity();
        when(categoryRepository.findEntityByIdAndUserId(3L, 1L)).thenReturn(Optional.of(entity));
        doThrow(new ServiceCategoryInUseException("Service category is in use", null))
                .when(categoryRepository).deleteAndFlush(entity);
        mvc.perform(delete("/api/service-categories/3")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Service category is in use"));
        mvc.perform(get("/api/service-categories/9")).andExpect(status().isNotFound());
        mvc.perform(put("/api/service-categories/9").contentType("application/json").content("{\"name\":\"X\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/service-categories/9")).andExpect(status().isNotFound());
    }

    @Test
    void servicesAreScopedAndRejectForeignCategoryReferences() throws Exception {
        authenticate();
        Service service = new Service();
        service.setId(11L);
        service.setTitle("Title");
        service.setCategoryId(3L);
        service.setCategoryName("Design");
        service.setTaxId(10L);
        when(serviceRepository.findServicesByUserId(1L)).thenReturn(List.of(service));
        ServiceEntity ownedEntity = new ServiceEntity();
        ownedEntity.setDefaultTaxId(10L);
        when(serviceRepository.findEntityByIdAndUserId(11L, 1L)).thenReturn(Optional.of(ownedEntity));
        mvc.perform(get("/api/services")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].serviceId").value(11))
                .andExpect(jsonPath("$[0].categoryId").value(3))
                .andExpect(jsonPath("$[0].categoryName").value("Design"))
                .andExpect(jsonPath("$[0].taxId").value(10));
        mvc.perform(post("/api/services").contentType("application/json").content("{\"title\":\"T\",\"taxId\":10,\"categoryId\":99}"))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/services/11").contentType("application/json").content("{\"title\":\"T\",\"taxId\":10,\"categoryId\":99}"))
                .andExpect(status().isNotFound());
        mvc.perform(patch("/api/services/11/category").contentType("application/json").content("{\"categoryId\":99}"))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/services/99")).andExpect(status().isNotFound());
        verify(serviceRepository).findServicesByUserId(1L);
    }

    @Test
    void serviceCreateUpdateAndPatchPermitUncategorizedServices() throws Exception {
        authenticate();
        ServiceEntity entity = new ServiceEntity();
        entity.setId(11L);
        when(serviceRepository.findEntityByIdAndUserId(11L, 1L)).thenReturn(Optional.of(entity));
        when(serviceRepository.save(any(ServiceEntity.class))).thenAnswer(invocation -> {
            ServiceEntity saved = invocation.getArgument(0);
            Service response = new Service();
            response.setId(11L);
            response.setTitle(saved.getTitle());
            response.setDescription(saved.getDescription());
            response.setTaxId(saved.getDefaultTaxId());
            response.setUnitId(saved.getUnitId());
            return response;
        });
        mvc.perform(post("/api/services").contentType("application/json")
                        .content("{\"title\":\"Created\",\"description\":\"A\",\"categoryId\":null,\"taxId\":10}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Created"))
                .andExpect(jsonPath("$.categoryId").doesNotExist())
                .andExpect(jsonPath("$.taxId").value(10))
                .andExpect(jsonPath("$.unitId").doesNotExist());
        mvc.perform(post("/api/services").contentType("application/json")
                        .content("{\"title\":\"  \",\"description\":\"A\",\"categoryId\":null,\"taxId\":10}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Service title is required"));
        mvc.perform(post("/api/services").contentType("application/json")
                        .content("{\"title\":\"Created\",\"description\":\"A\",\"categoryId\":null}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/services").contentType("application/json").content("null"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/services/11").contentType("application/json")
                        .content("{\"title\":\"Updated\",\"description\":\"B\",\"taxId\":10,\"unitId\":7}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Updated"))
                .andExpect(jsonPath("$.taxId").value(10))
                .andExpect(jsonPath("$.unitId").value(7));
        mvc.perform(patch("/api/services/11/category").contentType("application/json").content("{\"categoryId\":null}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.serviceId").value(11))
                .andExpect(jsonPath("$.categoryId").doesNotExist());
        entity.setDefaultTaxId(null);
        mvc.perform(patch("/api/services/11/category").contentType("application/json").content("{\"categoryId\":null}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Service tax is required"));
        mvc.perform(patch("/api/services/11/category").contentType("application/json").content("null"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(categoryRepository);
    }

    @Test
    void serviceWritesRejectMissingNullAndMalformedBodies() throws Exception {
        List<String> bodies = List.of("", "null", "{");
        for (String body : bodies) {
            List<MockHttpServletRequestBuilder> requests = List.of(
                    post("/api/services"), put("/api/services/11"), patch("/api/services/11/category"));
            for (MockHttpServletRequestBuilder request : requests) {
                mvc.perform(request.contentType("application/json").content(body))
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.status").value(400))
                        .andExpect(jsonPath("$.error").value("Bad Request"))
                        .andExpect(jsonPath("$.message").value("Request body is missing or malformed"))
                        .andExpect(jsonPath("$.timestamp").exists());
            }
        }
        verifyNoInteractions(users, categoryRepository, serviceRepository);
    }

    @Test
    void allTouchedEndpointsRejectAnonymousAuthentication() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
                "key", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));
        List<MockHttpServletRequestBuilder> requests = List.of(
                get("/api/service-categories"), get("/api/service-categories/1"),
                post("/api/service-categories").contentType("application/json").content("{\"name\":\"X\"}"),
                put("/api/service-categories/1").contentType("application/json").content("{\"name\":\"X\"}"),
                delete("/api/service-categories/1"), get("/api/services"),
                post("/api/services").contentType("application/json").content("{\"title\":\"X\",\"taxId\":1}"),
                put("/api/services/1").contentType("application/json").content("{\"title\":\"X\",\"taxId\":1}"),
                patch("/api/services/1/category").contentType("application/json").content("{}"),
                delete("/api/services/1"));
        for (MockHttpServletRequestBuilder request : requests) {
            mvc.perform(request).andExpect(status().isUnauthorized());
        }
        verifyNoInteractions(users, categoryRepository, serviceRepository);
    }

    @Test
    void rejectsBlankAndUnauthenticatedPrincipals() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("  ", null, "ROLE_USER"));
        mvc.perform(get("/api/services")).andExpect(status().isUnauthorized());
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("uid", null));
        mvc.perform(get("/api/services")).andExpect(status().isUnauthorized());
        verifyNoInteractions(users);
    }
}
