package com.thirdmoira.offer_backend.api;

import com.thirdmoira.offer_backend.api.security.FirebaseAuthFilter;
import com.thirdmoira.offer_backend.data.config.security.SecurityConfig;
import com.thirdmoira.offer_backend.data.mappers.ApiDomainTaxeMapper;
import com.thirdmoira.offer_backend.data.mappers.ApiDomainUnitMapper;
import com.thirdmoira.offer_backend.domain.ServiceService;
import com.thirdmoira.offer_backend.domain.TaxeService;
import com.thirdmoira.offer_backend.domain.UnitService;
import com.thirdmoira.offer_backend.domain.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ServiceController.class)
@Import({SecurityConfig.class, FirebaseAuthFilter.class})
class ServiceSecurityHttpTest {
    @Autowired private MockMvc mvc;
    @MockBean private ServiceService services;
    @MockBean private UserService users;
    @MockBean private TaxeService taxes;
    @MockBean private UnitService units;
    @MockBean private ApiDomainTaxeMapper taxeMapper;
    @MockBean private ApiDomainUnitMapper unitMapper;

    @Test
    void realSecurityChainRejectsAnonymousRequest() throws Exception {
        mvc.perform(get("/api/services")).andExpect(status().isUnauthorized());
        verifyNoInteractions(users, services);
    }

    @Test
    void corsAllowsPatchPreflight() throws Exception {
        mvc.perform(options("/api/services/1/category")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "PATCH")
                        .header("Access-Control-Request-Headers", "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().string("Access-Control-Allow-Methods", org.hamcrest.Matchers.containsString("PATCH")));
    }
}
