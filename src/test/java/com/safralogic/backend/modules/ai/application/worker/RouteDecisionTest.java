package com.safralogic.backend.modules.ai.application.worker;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RouteDecisionTest {

    @Test
    @DisplayName("Deve conter SIMPLE_AGRO_QUERY e não deve conter as 3 rotas individuais removidas")
    void should_have_simple_agro_query_and_not_have_individual_routes() {
        List<String> names = Arrays.stream(RouteDecision.values())
                .map(Enum::name)
                .toList();

        assertTrue(names.contains("SIMPLE_AGRO_QUERY"), "Deve ter SIMPLE_AGRO_QUERY");
        assertFalse(names.contains("AGROTERMOS_QUERY"), "Não deve ter AGROTERMOS_QUERY");
        assertFalse(names.contains("AGROFIT_QUERY"), "Não deve ter AGROFIT_QUERY");
        assertFalse(names.contains("RESPONDE_AGRO_QUERY"), "Não deve ter RESPONDE_AGRO_QUERY");
    }

    @Test
    @DisplayName("Deve manter todas as rotas de sistema (não agronômicas)")
    void should_keep_system_routes() {
        List<String> names = Arrays.stream(RouteDecision.values())
                .map(Enum::name)
                .toList();

        assertTrue(names.contains("PRODUCER_REGISTRATION"));
        assertTrue(names.contains("FARM_CREATION"));
        assertTrue(names.contains("FIELD_CREATION"));
        assertTrue(names.contains("OPERATION_QUERY"));
        assertTrue(names.contains("OPERATION_CREATION"));
        assertTrue(names.contains("SOIL_ANALYSIS_QUERY"));
        assertTrue(names.contains("ORCHESTRATOR_QUERY"));
    }
}
