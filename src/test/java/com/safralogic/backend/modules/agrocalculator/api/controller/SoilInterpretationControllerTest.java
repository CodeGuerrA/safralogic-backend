package com.safralogic.backend.modules.agrocalculator.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import org.springframework.http.MediaType;
import com.safralogic.backend.modules.agrocalculator.application.service.RecommendFertilizationService;
import com.safralogic.backend.modules.agrocalculator.domain.enums.FieldCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.Nutrient;
import com.safralogic.backend.modules.agrocalculator.domain.model.FertilizationRecommendation;
import com.safralogic.backend.modules.agrocalculator.domain.model.NutrientDose;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.safralogic.backend.modules.agrocalculator.application.service.InterpretSoilLayerService;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretedAttribute;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;
import com.safralogic.backend.modules.agrocalculator.domain.model.AttributeInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilInterpretation;
import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisNotFoundException;
import com.safralogic.backend.shared.config.security.JwtAuthConverter;
import com.safralogic.backend.shared.config.security.SecurityConfig;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;

/** As classes de uma camada pela borda HTTP (INT-01): em nome do token; laudo alheio é 404. */
@WebMvcTest(SoilInterpretationController.class)
@Import({ SecurityConfig.class, JwtAuthConverter.class })
@ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
@TestPropertySource(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8080/realms/safra-logic/protocol/openid-connect/certs")
class SoilInterpretationControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private InterpretSoilLayerService interpretService;
    @MockitoBean private RecommendFertilizationService fertilizationService;

    @Test
    void devolveAClasseComAEscalaEAsPremissas_eOMotivoQuandoNaoHaClasse() throws Exception {
        InterpretationTable table = InterpretationTable.of("Anexo 6, Tabela 12", InterpretationUnit.MG_DM3,
                InterpretationTable.upTo("Baixo", "25"), InterpretationTable.upTo("Médio", "50"),
                InterpretationTable.upTo("Adequado", "80"), InterpretationTable.above("Alto"));
        when(interpretService.interpret(14L, 11L, "user-1")).thenReturn(new SoilInterpretation(SoilRegion.CERRADO, "Cerrado: correção do solo e adubação, 2ª ed.",
                List.of(AttributeInterpretation.available(InterpretedAttribute.POTASSIUM, new BigDecimal("94"), table,
                        List.of("Considera o K extraído por Mehlich-1.")),
                        AttributeInterpretation.notAvailable(InterpretedAttribute.MAGNESIUM, new BigDecimal("0.74"),
                                InterpretationUnit.CMOLC_DM3, "Só para a camada de 0 a 20 cm."))));

        mockMvc.perform(get("/api/v1/soil-analyses/14/layers/11/interpretation")
                        .with(jwt().jwt(t -> t.subject("user-1"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.region").value("CERRADO"))
                .andExpect(jsonPath("$.manual").value("Cerrado: correção do solo e adubação, 2ª ed."))
                .andExpect(jsonPath("$.attributes[0].attribute").value("POTASSIUM"))
                .andExpect(jsonPath("$.attributes[0].label").value("Potássio (K)"))
                .andExpect(jsonPath("$.attributes[0].status").value("AVAILABLE"))
                .andExpect(jsonPath("$.attributes[0].value").value(94))
                .andExpect(jsonPath("$.attributes[0].unitSymbol").value("mg/dm³"))
                .andExpect(jsonPath("$.attributes[0].className").value("Alto"))
                .andExpect(jsonPath("$.attributes[0].position").value(4))
                .andExpect(jsonPath("$.attributes[0].scale[2]").value("Adequado"))
                .andExpect(jsonPath("$.attributes[0].assumptions[0]").value("Considera o K extraído por Mehlich-1."))
                .andExpect(jsonPath("$.attributes[1].status").value("NOT_AVAILABLE"))
                .andExpect(jsonPath("$.attributes[1].reason").value("Só para a camada de 0 a 20 cm."));
    }

    @Test
    void laudoDeOutroUsuario_e404() throws Exception {
        when(interpretService.interpret(14L, 11L, "outro")).thenThrow(new SoilAnalysisNotFoundException(14L));

        mockMvc.perform(get("/api/v1/soil-analyses/14/layers/11/interpretation")
                        .with(jwt().jwt(t -> t.subject("outro"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void adubacao_devolveAsDosesEOMotivoQuandoNaoHaDose() throws Exception {
        when(fertilizationService.recommend(eq(14L), eq(11L), any(), eq("user-1"))).thenReturn(
                new FertilizationRecommendation(SoilRegion.CERRADO, "Cerrado: correção do solo e adubação, 2ª ed.",
                        FieldCrop.CORN, List.of(NutrientDose.of(Nutrient.N, "1/5 a 1/3 no plantio", new BigDecimal("80"),
                                "Sousa & Lobato (2004)", "RNC 200 − SNS 140"),
                                NutrientDose.none(Nutrient.P2O5, "Manutenção (sulco)", "Sem classe de P.")),
                        List.of("Considera sistema de sequeiro.")));

        mockMvc.perform(post("/api/v1/soil-analyses/14/layers/11/fertilization").with(csrf())
                        .with(jwt().jwt(t -> t.subject("user-1")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedYield\": 10, \"previousCrop\": \"LEGUME\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cropLabel").value("Milho"))
                .andExpect(jsonPath("$.doses[0].nutrientLabel").value("N"))
                .andExpect(jsonPath("$.doses[0].minimum").value(80))
                .andExpect(jsonPath("$.doses[1].reason").value("Sem classe de P."))
                .andExpect(jsonPath("$.assumptions[0]").value("Considera sistema de sequeiro."));
    }

    @Test
    void adubacao_semProdutividade_e400() throws Exception {
        mockMvc.perform(post("/api/v1/soil-analyses/14/layers/11/fertilization").with(csrf())
                        .with(jwt().jwt(t -> t.subject("user-1")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }
}
