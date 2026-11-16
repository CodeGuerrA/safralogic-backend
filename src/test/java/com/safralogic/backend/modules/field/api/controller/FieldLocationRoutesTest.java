package com.safralogic.backend.modules.field.api.controller;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.field.api.mapper.FieldApiMapperImpl;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacadeImpl;
import com.safralogic.backend.modules.field.application.service.CreateFieldService;
import com.safralogic.backend.modules.field.application.service.DeleteFieldService;
import com.safralogic.backend.modules.field.application.service.FindFieldService;
import com.safralogic.backend.modules.field.application.service.ListFieldOwnerSummariesService;
import com.safralogic.backend.modules.field.application.service.ListFieldService;
import com.safralogic.backend.modules.field.application.service.RestoreFieldService;
import com.safralogic.backend.modules.field.application.service.UpdateFieldLocationService;
import com.safralogic.backend.modules.field.application.service.UpdateFieldService;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.field.domain.port.FieldUpdatePort;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.exception.handler.BusinessExceptionHandler;
import com.safralogic.backend.shared.exception.handler.ExceptionResponseBuilder;
import com.safralogic.backend.shared.exception.handler.GenericExceptionHandler;
import com.safralogic.backend.shared.exception.handler.I18nMessageResolver;
import com.safralogic.backend.shared.exception.handler.PersistenceExceptionHandler;
import com.safralogic.backend.shared.exception.handler.SecurityExceptionHandler;
import com.safralogic.backend.shared.exception.handler.ValidationExceptionHandler;

/**
 * Rotas do ponto do talhão com o que importa de verdade: validação, tratadores de erro reais, serviços reais e
 * mapper real. Só a persistência é em memória e a posse da fazenda é do usuário "user-a".
 */
@WebMvcTest(FieldController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class, FieldModuleFacadeImpl.class, FindFieldService.class,
        UpdateFieldService.class, UpdateFieldLocationService.class, FieldApiMapperImpl.class,
        BusinessExceptionHandler.class, ValidationExceptionHandler.class, I18nMessageResolver.class,
        ExceptionResponseBuilder.class, FieldLocationRoutesTest.InMemory.class })
@org.springframework.test.context.TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class FieldLocationRoutesTest {

    private static final Map<Long, Field> DB = new HashMap<>();

    @TestConfiguration
    static class InMemory {
        @Bean
        FieldFindPort findPort() {
            return new FieldFindPort() {
                @Override
                public Optional<Field> findById(Long id) {
                    return Optional.ofNullable(DB.get(id));
                }

                @Override
                public Optional<Field> findByCreatorAndClientRequestId(String createdBy, UUID clientRequestId) {
                    return Optional.empty();
                }

                @Override
                public List<Field> findByFarmId(Long farmId) {
                    return List.of();
                }

                @Override
                public Optional<Field> findFieldByIdentification(String userId, String identification) {
                    return Optional.empty();
                }
            };
        }

        @Bean
        FieldUpdatePort updatePort() {
            return field -> {
                DB.put(field.getId(), field);
                return field;
            };
        }

        @Bean
        FarmFindPort farmFindPort() {
            FarmFindPort port = mock(FarmFindPort.class);
            when(port.findById(eq(2L), eq("user-a"))).thenReturn(Optional.of(mock(Farm.class)));
            when(port.findById(eq(2L), eq("user-b"))).thenReturn(Optional.empty());
            return port;
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CreateFieldService createFieldService;
    @MockitoBean
    private ListFieldService listFieldService;
    @MockitoBean
    private DeleteFieldService deleteFieldService;
    @MockitoBean
    private RestoreFieldService restoreFieldService;
    /** Usado só pela rotina dos alertas; as rotas do ponto não passam por ele. */
    @MockitoBean
    private ListFieldOwnerSummariesService listOwnerSummariesService;
    @MockitoBean
    private SecurityExceptionHandler securityHandler;
    @MockitoBean
    private PersistenceExceptionHandler persistenceHandler;
    @MockitoBean
    private GenericExceptionHandler genericHandler;

    @BeforeEach
    void seed() {
        DB.clear();
        DB.put(1L, Field.builder().id(1L).farmId(2L).identification("Gleba A").area(new BigDecimal("100"))
                .soilType("Argiloso").currentCrop("Soja").build());
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor as(String user) {
        return jwt().jwt(builder -> builder.subject(user));
    }

    @Test
    void patch_outOfRangeLatitude_is400() throws Exception {
        mockMvc.perform(patch("/api/v1/fields/1/location").with(as("user-a")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"latitude\": 95, \"longitude\": -56.08}")).andExpect(status().isBadRequest());
    }

    @Test
    void patch_missingLongitude_is400() throws Exception {
        mockMvc.perform(patch("/api/v1/fields/1/location").with(as("user-a")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"latitude\": -13.45}")).andExpect(status().isBadRequest());
    }

    @Test
    void patch_fieldOfAnotherAccount_is404() throws Exception {
        mockMvc.perform(patch("/api/v1/fields/1/location").with(as("user-b")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"latitude\": -13.45, \"longitude\": -56.08}")).andExpect(status().isNotFound());
    }

    @Test
    void get_fieldOfAnotherAccount_is404() throws Exception {
        mockMvc.perform(get("/api/v1/fields/1").with(as("user-b"))).andExpect(status().isNotFound());
    }

    @Test
    void get_missingField_is404() throws Exception {
        mockMvc.perform(get("/api/v1/fields/99").with(as("user-a"))).andExpect(status().isNotFound());
    }

    @Test
    void patchThenPutThenGet_keepsThePoint() throws Exception {
        mockMvc.perform(patch("/api/v1/fields/1/location").with(as("user-a")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"latitude\": -13.452134, \"longitude\": -56.089201}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.latitude").value(-13.452134));

        mockMvc.perform(put("/api/v1/fields/1").with(as("user-a")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identification\":\"Gleba A2\",\"area\":120.5,\"currentCrop\":\"Milho\",\"soilType\":\"Argiloso\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/fields/1").with(as("user-a")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.identification").value("Gleba A2"))
                .andExpect(jsonPath("$.latitude").value(-13.452134))
                .andExpect(jsonPath("$.longitude").value(-56.089201));
    }
}
