package com.safralogic.backend.modules.ai.application.worker;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

class RouteDecisionTest {

    @Test
    @DisplayName("Deve conter as rotas simplificadas")
    void should_have_simplified_routes() {
        List<String> names = Arrays.stream(RouteDecision.values())
                .map(Enum::name)
                .toList();

        assertTrue(names.contains("PRODUCER"));
        assertTrue(names.contains("FARM"));
        assertTrue(names.contains("FIELD"));
        assertTrue(names.contains("OPERATION"));
        assertTrue(names.contains("SOIL_ANALYSIS"));
        assertTrue(names.contains("CONSULTANCY"));
        assertTrue(names.contains("AGROFIT"));
        assertTrue(names.contains("RESPONDEAGRO"));
        assertTrue(names.contains("AGROTERMOS"));
        assertTrue(names.contains("SIMPLE_AGRO"));

        assertFalse(names.contains("SIMPLE_AGRO_QUERY"));
        assertFalse(names.contains("PRODUCER_REGISTRATION"));
    }
}
