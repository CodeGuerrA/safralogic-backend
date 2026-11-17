package com.safralogic.backend.modules.zarc.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.zarc.application.facade.FieldPlantingReader;
import com.safralogic.backend.modules.zarc.application.facade.FieldProfileWriter;
import com.safralogic.backend.modules.zarc.domain.dto.AppliedProfile;
import com.safralogic.backend.modules.zarc.domain.dto.FieldPlantingView;
import com.safralogic.backend.modules.zarc.domain.dto.PlantingEvaluation;
import com.safralogic.backend.modules.zarc.domain.dto.SeasonPlanView;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingEvaluationStatus;
import com.safralogic.backend.modules.zarc.domain.model.ZarcCyclePlan;
import com.safralogic.backend.modules.zarc.domain.model.ZarcFieldProfile;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingWindowStatus;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow.CropWindows;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow.CycleWindow;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow.SoilSource;
import com.safralogic.backend.modules.zarc.domain.model.PlantingManagement;
import com.safralogic.backend.modules.zarc.domain.model.RiskLevel;
import com.safralogic.backend.modules.zarc.domain.model.SoilGroup;
import com.safralogic.backend.modules.zarc.domain.model.ZarcCrop;
import com.safralogic.backend.modules.zarc.domain.model.ZarcMunicipality;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;
import com.safralogic.backend.shared.exception.handler.BusinessExceptionHandler;
import com.safralogic.backend.shared.exception.handler.ExceptionResponseBuilder;
import com.safralogic.backend.shared.exception.handler.GenericExceptionHandler;
import com.safralogic.backend.shared.exception.handler.I18nMessageResolver;
import com.safralogic.backend.shared.exception.handler.PersistenceExceptionHandler;
import com.safralogic.backend.shared.exception.handler.SecurityExceptionHandler;
import com.safralogic.backend.shared.exception.handler.ValidationExceptionHandler;

@WebMvcTest(ZarcController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class, AdvancedGlobalExceptionHandler.class,
        BusinessExceptionHandler.class, I18nMessageResolver.class, ExceptionResponseBuilder.class })
@org.springframework.test.context.TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class ZarcControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FieldPlantingReader plantingReader;
    @MockitoBean
    private FieldProfileWriter profileWriter;
    @MockitoBean
    private ValidationExceptionHandler validationHandler;
    @MockitoBean
    private SecurityExceptionHandler securityHandler;
    @MockitoBean
    private PersistenceExceptionHandler persistenceHandler;
    @MockitoBean
    private GenericExceptionHandler genericHandler;

    private static FieldPlantingWindow available() {
        List<RiskLevel> risks = new ArrayList<>();
        for (int i = 1; i <= 36; i++) {
            risks.add(i == 29 ? RiskLevel.RISK_30 : RiskLevel.NONE);
        }
        return new FieldPlantingWindow(PlantingWindowStatus.AVAILABLE, "Soja",
                new ZarcMunicipality(3170206L, "Uberlândia", "MG"), SoilSource.LAB_REPORT,
                List.of(new CropWindows(ZarcCrop.SOYBEAN, "2026/2027", "Port.398_de_11-11-2026", SoilGroup.AD3, 1,
                        List.of(1, 2, 3, 4), true, List.of(new CycleWindow(20, "Grupo I", risks)))),
                List.of(SoilGroup.AD3, SoilGroup.AD5), PlantingManagement.SEQUEIRO,
                List.of(PlantingManagement.SEQUEIRO, PlantingManagement.IRRIGADO), null);
    }

    private static FieldPlantingView view(FieldPlantingWindow window) {
        return new FieldPlantingView(window, new AppliedProfile(PlantingManagement.SEQUEIRO, null, false),
                Optional.empty());
    }

    @Test
    @DisplayName("GET devolve a janela com o risco de cada decêndio em porcentagem")
    void getPlantingWindow_ownedField_retornaWindowComRisks() throws Exception {
        when(plantingReader.view(7L, "user-a", null, null, null)).thenReturn(view(available()));

        mockMvc.perform(get("/api/v1/fields/7/planting-window").with(jwt().jwt(b -> b.subject("user-a"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.municipality.ibgeCode").value(3170206))
                .andExpect(jsonPath("$.soilSource").value("LAB_REPORT"))
                .andExpect(jsonPath("$.crops[0].crop").value("Soja"))
                .andExpect(jsonPath("$.crops[0].ordinance").value("Port.398_de_11-11-2026"))
                .andExpect(jsonPath("$.crops[0].soilGroup.code").value(13))
                .andExpect(jsonPath("$.crops[0].cycles[0].cycleLabel").value("Grupo I"))
                .andExpect(jsonPath("$.crops[0].cycles[0].decendios.length()").value(36))
                .andExpect(jsonPath("$.crops[0].cycles[0].decendios[28]").value(30))
                .andExpect(jsonPath("$.crops[0].cycles[0].decendios[0]").value(0))
                .andExpect(jsonPath("$.soilOptions[1].label").value("AD5"))
                .andExpect(jsonPath("$.management").value("SEQUEIRO"))
                .andExpect(jsonPath("$.managementOptions[1]").value("IRRIGADO"))
                .andExpect(jsonPath("$.managementLevels.length()").value(4))
                .andExpect(jsonPath("$.managementLevel").value(1))
                .andExpect(jsonPath("$.managementLevelAssumed").value(true))
                .andExpect(jsonPath("$.crops[0].managementLevel").value(1))
                .andExpect(jsonPath("$.crops[0].managementLevels[3]").value(4))
                .andExpect(jsonPath("$.crops[0].managementLevelAssumed").value(true));
    }

    @Test
    @DisplayName("Grupo do laudo: o JSON traz de qual laudo veio a água disponível e a argila, com id, arquivo e dia")
    void getPlantingWindow_grupoDoLaudo_devolveAsFontesDeCadaDado() throws Exception {
        FieldPlantingWindow base = available();
        FieldPlantingWindow withSources = new FieldPlantingWindow(base.status(), base.cropText(), base.municipality(),
                base.soilSource(), base.crops(), base.soilOptions(), base.management(), base.managementOptions(), null,
                new FieldPlantingWindow.ReportSource(41L, "granulometria-2023.pdf", LocalDate.of(2023, 3, 1)),
                new FieldPlantingWindow.ReportSource(57L, "quimica-2026.pdf", null));
        when(plantingReader.view(7L, "user-a", null, null, null)).thenReturn(view(withSources));

        mockMvc.perform(get("/api/v1/fields/7/planting-window").with(jwt().jwt(b -> b.subject("user-a"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableWaterSource.soilAnalysisId").value(41))
                .andExpect(jsonPath("$.availableWaterSource.fileName").value("granulometria-2023.pdf"))
                .andExpect(jsonPath("$.availableWaterSource.reportDate").value("2023-03-01"))
                .andExpect(jsonPath("$.claySource.soilAnalysisId").value(57))
                .andExpect(jsonPath("$.claySource.fileName").value("quimica-2026.pdf"))
                .andExpect(jsonPath("$.claySource.reportDate").doesNotExist());
    }

    @Test
    @DisplayName("Sem laudo de origem (solo informado, salvo ou sem laudo), as fontes saem nulas e os campos antigos não mudam")
    void getPlantingWindow_semLaudoDeOrigem_fontesNulas() throws Exception {
        when(plantingReader.view(7L, "user-a", null, null, null)).thenReturn(view(available()));

        mockMvc.perform(get("/api/v1/fields/7/planting-window").with(jwt().jwt(b -> b.subject("user-a"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.soilSource").value("LAB_REPORT"))
                .andExpect(jsonPath("$.availableWaterSource").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.claySource").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.soilDataGap").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    @DisplayName("Laudo só com argila: o JSON diz SOIL_DATA_MISSING com o motivo MISSING_FRACTIONS")
    void getPlantingWindow_laudoSemFractions_devolveSoilDataGap() throws Exception {
        FieldPlantingWindow missing = FieldPlantingWindow.without(PlantingWindowStatus.SOIL_DATA_MISSING, "Soja",
                new ZarcMunicipality(3170206L, "Uberlândia", "MG"), List.of(SoilGroup.AD3), PlantingManagement.SEQUEIRO,
                List.of(PlantingManagement.SEQUEIRO), FieldPlantingWindow.SoilDataGap.MISSING_FRACTIONS);
        when(plantingReader.view(7L, "user-a", null, null, null)).thenReturn(view(missing));

        mockMvc.perform(get("/api/v1/fields/7/planting-window").with(jwt().jwt(b -> b.subject("user-a"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SOIL_DATA_MISSING"))
                .andExpect(jsonPath("$.soilDataGap").value("MISSING_FRACTIONS"));
    }

    @Test
    @DisplayName("management e managementLevel são repassados ao caso de uso (nome do manejo sem diferenciar caixa)")
    void getPlantingWindow_managementELevel_repassaAoUseCase() throws Exception {
        when(plantingReader.view(eq(7L), eq("user-a"), any(), eq(PlantingManagement.IRRIGADO), eq(2)))
                .thenReturn(view(available()));

        mockMvc.perform(get("/api/v1/fields/7/planting-window?management=irrigado&managementLevel=2")
                .with(jwt().jwt(b -> b.subject("user-a")))).andExpect(status().isOk());

        verify(plantingReader).view(7L, "user-a", null, PlantingManagement.IRRIGADO, 2);
    }

    @ParameterizedTest(name = "{0} responde 400 e o caso de uso nem é chamado")
    @ValueSource(strings = { "management=MOLHADO", "managementLevel=0", "managementLevel=5", "managementLevel=-1" })
    @DisplayName("Manejo desconhecido e NM fora de 1 a 4 respondem 400 pelo handler real")
    void getPlantingWindow_managementOuLevelInvalidos_respondeBadRequest(String query) throws Exception {
        mockMvc.perform(get("/api/v1/fields/7/planting-window?" + query).with(jwt().jwt(b -> b.subject("user-a"))))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(plantingReader);
    }

    @Test
    @DisplayName("soilCode válido é repassado como grupo de solo informado")
    void getPlantingWindow_informedSoil_repassaOSoilGroup() throws Exception {
        when(plantingReader.view(eq(7L), eq("user-a"), eq(SoilGroup.AD5), any(), any())).thenReturn(view(available()));

        mockMvc.perform(get("/api/v1/fields/7/planting-window?soilCode=15").with(jwt().jwt(b -> b.subject("user-a"))))
                .andExpect(status().isOk());

        verify(plantingReader).view(7L, "user-a", SoilGroup.AD5, null, null);
    }

    @Test
    @DisplayName("soilCode inexistente responde 400 pelo handler real e o caso de uso nem é chamado")
    void getPlantingWindow_soilCodeInexistente_respondeBadRequest() throws Exception {
        mockMvc.perform(get("/api/v1/fields/7/planting-window?soilCode=99").with(jwt().jwt(b -> b.subject("user-a"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verifyNoInteractions(plantingReader);
    }

    @Test
    @DisplayName("Sem token a rota é recusada")
    void getPlantingWindow_semToken_respondeUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/fields/7/planting-window")).andExpect(status().isUnauthorized());
    }

    // ---- perfil, avaliação e plano na janela ----

    @Test
    @DisplayName("GET traz o perfil do talhão e o plano da safra com a avaliação, sem mudar o resto da resposta")
    void getPlantingWindow_comProfileEPlan_incluiOsDois() throws Exception {
        PlantingEvaluation evaluation = new PlantingEvaluation(PlantingEvaluationStatus.IN_WINDOW,
                LocalDate.of(2026, 10, 15), 29, 30, "Port.398_de_11-11-2026", "2026/2027", 20, "SEQUEIRO", 2, false,
                null);
        when(plantingReader.view(7L, "user-a", null, null, null)).thenReturn(new FieldPlantingView(available(),
                new AppliedProfile(PlantingManagement.SEQUEIRO, 2, true), Optional.of(new SeasonPlanView(55L,
                        new ZarcCyclePlan(20, LocalDate.of(2026, 10, 15)), evaluation))));

        mockMvc.perform(get("/api/v1/fields/7/planting-window").with(jwt().jwt(b -> b.subject("user-a"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.profile.management").value("SEQUEIRO"))
                .andExpect(jsonPath("$.profile.managementLevel").value(2))
                .andExpect(jsonPath("$.profile.saved").value(true))
                .andExpect(jsonPath("$.plan.cycleId").value(55))
                .andExpect(jsonPath("$.plan.cultivarCycleLabel").value("Grupo I"))
                .andExpect(jsonPath("$.plan.plannedPlantingDate").value("2026-10-15"))
                .andExpect(jsonPath("$.plan.evaluation.status").value("IN_WINDOW"))
                .andExpect(jsonPath("$.plan.evaluation.decendio").value(29))
                .andExpect(jsonPath("$.plan.evaluation.riskPercent").value(30));
    }

    @Test
    @DisplayName("GET sem perfil salvo e sem safra com plano: profile.saved falso e plan nulo")
    void getPlantingWindow_semProfileESemPlan_retornaSavedFalsoEPlanNulo() throws Exception {
        when(plantingReader.view(7L, "user-a", null, null, null)).thenReturn(view(available()));

        mockMvc.perform(get("/api/v1/fields/7/planting-window").with(jwt().jwt(b -> b.subject("user-a"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.saved").value(false))
                .andExpect(jsonPath("$.plan").doesNotExist());
    }

    @Test
    @DisplayName("Avaliação ao vivo: 200 com decêndio e risco, e repassa a data e o grupo ao caso de uso")
    void evaluate_validDate_retornaVerdictComDecendioERisk() throws Exception {
        when(plantingReader.evaluate(7L, "user-a", LocalDate.of(2026, 11, 25), 20)).thenReturn(new PlantingEvaluation(
                PlantingEvaluationStatus.OUT_OF_WINDOW, LocalDate.of(2026, 11, 25), 33, 0, "Port.398_de_11-11-2026",
                "2026/2027", 20, "SEQUEIRO", 1, true, null));

        mockMvc.perform(get("/api/v1/fields/7/planting-window/evaluation?date=2026-11-25&cultivarCycleCode=20")
                .with(jwt().jwt(b -> b.subject("user-a"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OUT_OF_WINDOW"))
                .andExpect(jsonPath("$.decendio").value(33))
                .andExpect(jsonPath("$.riskPercent").value(0))
                .andExpect(jsonPath("$.managementLevelAssumed").value(true));
    }

    @ParameterizedTest(name = "{0} responde 400 e a avaliação nem é calculada")
    @ValueSource(strings = { "cultivarCycleCode=20", "date=2026-11-25", "date=25/11/2026&cultivarCycleCode=20",
            "date=2026-02-31&cultivarCycleCode=20", "date=2026-11-25&cultivarCycleCode=abc" })
    @DisplayName("Avaliação com parâmetro faltando ou inválido é 400")
    void evaluation_invalidParams_are400(String query) throws Exception {
        mockMvc.perform(get("/api/v1/fields/7/planting-window/evaluation?" + query)
                .with(jwt().jwt(b -> b.subject("user-a")))).andExpect(status().isBadRequest());

        verifyNoInteractions(plantingReader);
    }

    @Test
    @DisplayName("Avaliação de talhão de outra conta: 404")
    void evaluate_otherOwner_respondeNotFound() throws Exception {
        when(plantingReader.evaluate(7L, "user-b", LocalDate.of(2026, 11, 25), 20)).thenThrow(
                new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 7L));

        mockMvc.perform(get("/api/v1/fields/7/planting-window/evaluation?date=2026-11-25&cultivarCycleCode=20")
                .with(jwt().jwt(b -> b.subject("user-b")))).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("PUT do perfil: 200 com o perfil salvo, repassando manejo (sem diferenciar caixa) e NM")
    void saveProfile_validProfile_retornaOProfileSalvo() throws Exception {
        when(profileWriter.saveProfile(eq(7L), eq("user-a"), any()))
                .thenReturn(new ZarcFieldProfile(PlantingManagement.IRRIGADO, 3));

        mockMvc.perform(put("/api/v1/fields/7/zarc-profile").with(jwt().jwt(b -> b.subject("user-a")))
                .contentType(MediaType.APPLICATION_JSON).content("{\"management\":\"irrigado\",\"managementLevel\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.management").value("IRRIGADO"))
                .andExpect(jsonPath("$.managementLevel").value(3))
                .andExpect(jsonPath("$.saved").value(true));

        verify(profileWriter).saveProfile(7L, "user-a", new ZarcFieldProfile(PlantingManagement.IRRIGADO, 3));
    }

    @Test
    @DisplayName("PUT do perfil com soilCode: grava o grupo de solo e o devolve no corpo")
    void saveProfile_withSoilCode_gravaEDevolveOSolo() throws Exception {
        when(profileWriter.saveProfile(eq(7L), eq("user-a"), any()))
                .thenReturn(new ZarcFieldProfile(PlantingManagement.SEQUEIRO, 2, SoilGroup.AD2));

        mockMvc.perform(put("/api/v1/fields/7/zarc-profile").with(jwt().jwt(b -> b.subject("user-a")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"management\":\"SEQUEIRO\",\"managementLevel\":2,\"soilCode\":12}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.soilCode").value(12));

        verify(profileWriter).saveProfile(7L, "user-a",
                new ZarcFieldProfile(PlantingManagement.SEQUEIRO, 2, SoilGroup.AD2));
    }

    @Test
    @DisplayName("PUT do perfil sem soilCode tira o solo salvo: o corpo não traz soilCode")
    void saveProfile_withoutSoilCode_gravaSemSolo() throws Exception {
        when(profileWriter.saveProfile(eq(7L), eq("user-a"), any()))
                .thenReturn(new ZarcFieldProfile(PlantingManagement.SEQUEIRO, null));

        mockMvc.perform(put("/api/v1/fields/7/zarc-profile").with(jwt().jwt(b -> b.subject("user-a")))
                .contentType(MediaType.APPLICATION_JSON).content("{\"management\":\"SEQUEIRO\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.soilCode").doesNotExist());

        verify(profileWriter).saveProfile(7L, "user-a", new ZarcFieldProfile(PlantingManagement.SEQUEIRO, null));
    }

    @Test
    @DisplayName("PUT do perfil com soilCode desconhecido é 400 e nada é gravado")
    void saveProfile_unknownSoilCode_is400() throws Exception {
        mockMvc.perform(put("/api/v1/fields/7/zarc-profile").with(jwt().jwt(b -> b.subject("user-a")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"management\":\"SEQUEIRO\",\"soilCode\":99}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(profileWriter);
    }

    @Test
    @DisplayName("PUT do perfil sem NM é válido: o nível fica nulo")
    void saveProfile_semLevel_aceitaEMantemLevelNulo() throws Exception {
        when(profileWriter.saveProfile(eq(7L), eq("user-a"), any()))
                .thenReturn(new ZarcFieldProfile(PlantingManagement.SEQUEIRO, null));

        mockMvc.perform(put("/api/v1/fields/7/zarc-profile").with(jwt().jwt(b -> b.subject("user-a")))
                .contentType(MediaType.APPLICATION_JSON).content("{\"management\":\"SEQUEIRO\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.managementLevel").doesNotExist());
    }

    @ParameterizedTest(name = "corpo {0} responde 400 e nada é gravado")
    @ValueSource(strings = { "{\"management\":\"MOLHADO\"}", "{\"management\":\"SEQUEIRO\",\"managementLevel\":0}",
            "{\"management\":\"SEQUEIRO\",\"managementLevel\":5}", "{\"managementLevel\":2}", "{}" })
    @DisplayName("PUT do perfil com manejo desconhecido, ausente ou NM fora de 1 a 4 é 400")
    void saveProfile_invalid_is400(String body) throws Exception {
        mockMvc.perform(put("/api/v1/fields/7/zarc-profile").with(jwt().jwt(b -> b.subject("user-a")))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());

        verifyNoInteractions(profileWriter);
    }

    @Test
    @DisplayName("PUT do perfil de talhão de outra conta: 404")
    void saveProfile_otherOwner_respondeNotFound() throws Exception {
        when(profileWriter.saveProfile(eq(7L), eq("user-b"), any())).thenThrow(
                new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 7L));

        mockMvc.perform(put("/api/v1/fields/7/zarc-profile").with(jwt().jwt(b -> b.subject("user-b")))
                .contentType(MediaType.APPLICATION_JSON).content("{\"management\":\"SEQUEIRO\"}"))
                .andExpect(status().isNotFound());
    }
}
