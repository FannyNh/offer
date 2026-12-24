package com.thirdmoira.offer_backend.api;

import com.thirdmoira.offer_backend.data.exceptions.GlobalExceptionHandler;
import com.thirdmoira.offer_backend.data.exceptions.InvalidTaxException;
import com.thirdmoira.offer_backend.data.exceptions.InvalidUnitException;
import com.thirdmoira.offer_backend.data.mappers.ApiDomainTaxeMapper;
import com.thirdmoira.offer_backend.data.mappers.ApiDomainUnitMapper;
import com.thirdmoira.offer_backend.domain.ServiceService;
import com.thirdmoira.offer_backend.domain.TaxeService;
import com.thirdmoira.offer_backend.domain.UnitService;
import com.thirdmoira.offer_backend.domain.UserService;
import com.thirdmoira.offer_backend.domain.models.Taxe;
import com.thirdmoira.offer_backend.domain.models.Unit;
import com.thirdmoira.offer_backend.domain.models.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ServiceTaxAndUnitHttpTest {
    private final ServiceService services = mock(ServiceService.class);
    private final UserService users = mock(UserService.class);
    private final TaxeService taxes = mock(TaxeService.class);
    private final UnitService units = mock(UnitService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        ServiceController controller = new ServiceController();
        ReflectionTestUtils.setField(controller, null, services, ServiceService.class);
        ReflectionTestUtils.setField(controller, null, users, UserService.class);
        ReflectionTestUtils.setField(controller, null, taxes, TaxeService.class);
        ReflectionTestUtils.setField(controller, null, units, UnitService.class);
        ReflectionTestUtils.setField(controller, null, Mappers.getMapper(ApiDomainTaxeMapper.class), ApiDomainTaxeMapper.class);
        ReflectionTestUtils.setField(controller, null, Mappers.getMapper(ApiDomainUnitMapper.class), ApiDomainUnitMapper.class);
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void allEndpointsRequireAuthenticatedUsers() throws Exception {
        List<Authentication> invalidAuthentications = List.of(
                new AnonymousAuthenticationToken("key", "anonymousUser",
                        AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")),
                new TestingAuthenticationToken("uid", null),
                new TestingAuthenticationToken("  ", null, "ROLE_USER"),
                new TestingAuthenticationToken(123L, null, "ROLE_USER"));
        assertUnauthorizedRequests();
        for (Authentication authentication : invalidAuthentications) {
            SecurityContextHolder.getContext().setAuthentication(authentication);
            assertUnauthorizedRequests();
        }
        verifyNoInteractions(users, taxes, units, services);
    }

    private void assertUnauthorizedRequests() throws Exception {
        for (MockHttpServletRequestBuilder request : List.of(
                get("/api/services/taxes"),
                post("/api/services/taxes").contentType(MediaType.APPLICATION_JSON).content("{\"rate\":20}"),
                put("/api/services/taxes/1").contentType(MediaType.APPLICATION_JSON).content("{\"rate\":20}"),
                get("/api/services/units"),
                post("/api/services/units").contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"h\",\"label\":\"Hour\"}"),
                get("/api/services/default-tax"),
                put("/api/services/default-tax").contentType(MediaType.APPLICATION_JSON).content("{\"taxId\":1}"))) {
            mvc.perform(request).andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.status").value(401))
                    .andExpect(jsonPath("$.message").value("Authentication required"));
        }
    }

    @Test
    void taxesAreCreatedAndListedForTheAuthenticatedOwner() throws Exception {
        authenticate("uid-1", 1L);
        List<Taxe> stored = new ArrayList<>();
        when(taxes.create(eq(1L), isNull(), eq(new BigDecimal("19.75")))).thenAnswer(invocation -> {
            Taxe tax = new Taxe();
            tax.setId(11L);
            tax.setUserId(1L);
            tax.setName(invocation.getArgument(1));
            tax.setRate(invocation.getArgument(2));
            stored.add(tax);
            return tax;
        });
        when(taxes.getTaxesForUser(1L)).thenAnswer(invocation -> List.copyOf(stored));

        mvc.perform(get("/api/services/taxes")).andExpect(status().isOk())
                .andExpect(content().json("[]", true));
        mvc.perform(post("/api/services/taxes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":null,\"rate\":19.75}"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"id\":11,\"name\":null,\"rate\":19.75}", true));
        mvc.perform(get("/api/services/taxes")).andExpect(status().isOk())
                .andExpect(content().json("[{\"id\":11,\"name\":null,\"rate\":19.75}]", true));
        verify(taxes).create(1L, null, new BigDecimal("19.75"));
        verify(taxes, times(2)).getTaxesForUser(1L);

        authenticate("uid-2", 2L);
        when(taxes.getTaxesForUser(2L)).thenReturn(List.of());
        mvc.perform(get("/api/services/taxes")).andExpect(status().isOk())
                .andExpect(content().json("[]", true));
        verify(taxes).getTaxesForUser(2L);
    }

    @Test
    void taxUpdateIsOwnerScoped() throws Exception {
        authenticate("uid-1", 1L);
        Taxe updated = new Taxe();
        updated.setId(11L);
        updated.setUserId(1L);
        updated.setName("Reduced");
        updated.setRate(new BigDecimal("8.50"));
        when(taxes.update(1L, 11L, "Reduced", new BigDecimal("8.50"))).thenReturn(updated);
        when(taxes.update(1L, 99L, null, new BigDecimal("20.00")))
                .thenThrow(new InvalidTaxException("Tax not found"));

        mvc.perform(put("/api/services/taxes/11").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Reduced\",\"rate\":8.50}"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"id\":11,\"name\":\"Reduced\",\"rate\":8.50}", true));
        mvc.perform(put("/api/services/taxes/99").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":null,\"rate\":20.00}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Tax not found"));

        verify(taxes).update(1L, 11L, "Reduced", new BigDecimal("8.50"));
        verify(taxes).update(1L, 99L, null, new BigDecimal("20.00"));
    }

    @Test
    void unitsCanBeCreatedAndListed() throws Exception {
        authenticate("uid-1", 1L);
        List<Unit> stored = new ArrayList<>();
        when(units.create("hour", "Hour")).thenAnswer(invocation -> {
            Unit unit = new Unit();
            unit.setId(7L);
            unit.setCode(invocation.getArgument(0));
            unit.setLabel(invocation.getArgument(1));
            stored.add(unit);
            return unit;
        });
        when(units.getUnits()).thenAnswer(invocation -> List.copyOf(stored));

        mvc.perform(get("/api/services/units")).andExpect(status().isOk())
                .andExpect(content().json("[]", true));
        mvc.perform(post("/api/services/units").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"hour\",\"label\":\"Hour\"}"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"id\":7,\"code\":\"hour\",\"label\":\"Hour\"}", true));
        mvc.perform(get("/api/services/units")).andExpect(status().isOk())
                .andExpect(content().json("[{\"id\":7,\"code\":\"hour\",\"label\":\"Hour\"}]", true));
        verify(units).create("hour", "Hour");
        verify(units, times(2)).getUnits();
        verify(users, times(3)).getUserByUid("uid-1");
    }

    @Test
    void defaultTaxCanBeSetReadChangedAndClearedPerUser() throws Exception {
        authenticate("uid-1", 1L);
        Map<Long, Long> defaults = new HashMap<>();
        doAnswer(invocation -> {
            Long userId = invocation.getArgument(0);
            Long taxId = invocation.getArgument(1);
            if (taxId == null) {
                defaults.remove(userId);
            } else {
                defaults.put(userId, taxId);
            }
            return null;
        }).when(users).setDefaultTaxId(anyLong(), nullable(Long.class));
        when(users.getDefaultTaxId(anyLong())).thenAnswer(invocation -> defaults.get(invocation.getArgument(0)));

        assertDefaultTax("{\"taxId\":null}");
        putDefaultTax("{\"taxId\":11}");
        assertDefaultTax("{\"taxId\":11}");
        putDefaultTax("{\"taxId\":12}");
        assertDefaultTax("{\"taxId\":12}");

        authenticate("uid-2", 2L);
        assertDefaultTax("{\"taxId\":null}");
        putDefaultTax("{\"taxId\":21}");
        assertDefaultTax("{\"taxId\":21}");

        authenticate("uid-1", 1L);
        putDefaultTax("{\"taxId\":null}");
        assertDefaultTax("{\"taxId\":null}");
        authenticate("uid-2", 2L);
        assertDefaultTax("{\"taxId\":21}");
        verify(users).setDefaultTaxId(1L, 11L);
        verify(users).setDefaultTaxId(1L, 12L);
        verify(users).setDefaultTaxId(1L, null);
        verify(users).setDefaultTaxId(2L, 21L);
    }

    @Test
    void defaultTaxRejectsForeignTaxWhenDomainServiceRejectsOwnership() throws Exception {
        authenticate("uid-1", 1L);
        doThrow(new InvalidTaxException("Tax not found")).when(users).setDefaultTaxId(1L, 99L);

        mvc.perform(put("/api/services/default-tax").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"taxId\":99}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Tax not found"));
        verify(users).setDefaultTaxId(1L, 99L);
    }

    @Test
    void domainValidationErrorsAreMappedByTheGlobalHandler() throws Exception {
        authenticate("uid-1", 1L);
        when(taxes.create(1L, "VAT", new BigDecimal("20")))
                .thenThrow(new InvalidTaxException("Invalid tax"));
        when(units.create("hour", "Hour"))
                .thenThrow(new InvalidUnitException("Unit code already exists with a different label"));

        mvc.perform(post("/api/services/taxes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"VAT\",\"rate\":20}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid tax"));
        mvc.perform(post("/api/services/units").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"hour\",\"label\":\"Hour\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Unit code already exists with a different label"));
        verify(taxes).create(1L, "VAT", new BigDecimal("20"));
        verify(units).create("hour", "Hour");
    }

    @Test
    void missingNullAndMalformedBodiesAreRejected() throws Exception {
        authenticate("uid-1", 1L);
        for (String body : List.of("", "null", "{")) {
            for (MockHttpServletRequestBuilder request : List.of(
                    post("/api/services/taxes"), post("/api/services/units"), put("/api/services/default-tax"))) {
                mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body))
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.status").value(400))
                        .andExpect(jsonPath("$.message").value("Request body is missing or malformed"));
            }
        }
        verifyNoInteractions(taxes, units);
        verify(users, never()).setDefaultTaxId(anyLong(), nullable(Long.class));
    }

    @Test
    void invalidFieldsAndIncorrectJsonTypesAreRejectedBeforeDelegation() throws Exception {
        authenticate("uid-1", 1L);
        for (String body : List.of("{}", "{\"rate\":null}", "{\"rate\":1234}", "{\"rate\":1.234}",
                "{\"rate\":\"not-a-number\"}")) {
            mvc.perform(post("/api/services/taxes").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        for (String body : List.of("{}", "{\"code\":\" \",\"label\":\"Hour\"}",
                "{\"code\":\"hour\",\"label\":\" \"}", "{\"code\":null,\"label\":\"Hour\"}")) {
            mvc.perform(post("/api/services/units").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(put("/api/services/default-tax").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"taxId\":\"not-a-number\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(taxes, units);
        verify(users, never()).setDefaultTaxId(anyLong(), nullable(Long.class));
    }

    private void authenticate(String uid, long userId) {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(uid, null, "ROLE_USER"));
        User user = new User();
        user.setUserId(userId);
        when(users.getUserByUid(uid)).thenReturn(user);
    }

    private void assertDefaultTax(String json) throws Exception {
        mvc.perform(get("/api/services/default-tax")).andExpect(status().isOk())
                .andExpect(content().json(json, true));
    }

    private void putDefaultTax(String json) throws Exception {
        mvc.perform(put("/api/services/default-tax").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk())
                .andExpect(content().json(json, true));
    }
}
