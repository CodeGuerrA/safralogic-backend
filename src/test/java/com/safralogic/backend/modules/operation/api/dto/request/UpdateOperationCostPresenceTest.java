package com.safralogic.backend.modules.operation.api.dto.request;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.operation.api.mapper.OperationApiMapperImpl;
import com.safralogic.backend.modules.operation.domain.dto.request.UpdateOperationDomainRequest;

import jakarta.validation.Validation;
import tools.jackson.databind.json.JsonMapper;

/**
 * O app do celular não manda o custo no PUT da operação: ausente mantém, null explícito limpa, valor troca.
 * Prova a ponta toda, do JSON ao pedido de domínio, com o Jackson 3 e os padrões do Jackson 2 (o que lê o corpo
 * HTTP no Boot 4, com spring.jackson.use-jackson2-defaults): lido pelo Jackson 2, este teste não pegava a anotação
 * que o Jackson 3 ignorava.
 */
class UpdateOperationCostPresenceTest {

    private static final String BASE = "\"fieldId\":1,\"type\":\"SPRAYING\",\"date\":\"2026-09-01\",\"time\":\"07:00:00\",\"area\":5";

    private final JsonMapper objectMapper = JsonMapper.builder().configureForJackson2().build();
    private final OperationApiMapperImpl mapper = new OperationApiMapperImpl();

    private UpdateOperationDomainRequest map(String json) throws Exception {
        return mapper.toDomainRequest(9L, objectMapper.readValue(json, UpdateOperationRequest.class), "user-1");
    }

    @Test
    void absentCost_keeps() throws Exception {
        UpdateOperationDomainRequest request = map("{" + BASE + "}");

        assertThat(request.cost()).isNull();
        assertThat(request.clearCost()).isFalse();
    }

    @Test
    void explicitNullCost_clears() throws Exception {
        UpdateOperationDomainRequest request = map("{" + BASE + ",\"cost\":null}");

        assertThat(request.cost()).isNull();
        assertThat(request.clearCost()).isTrue();
    }

    @Test
    void valueCost_replaces() throws Exception {
        UpdateOperationDomainRequest request = map("{" + BASE + ",\"cost\":1533.95}");

        assertThat(request.cost()).isEqualByComparingTo(new BigDecimal("1533.95"));
        assertThat(request.clearCost()).isFalse();
    }

    @Test
    void negativeCost_isStillRefusedByValidation() throws Exception {
        UpdateOperationRequest request = objectMapper.readValue("{" + BASE + ",\"cost\":-1}", UpdateOperationRequest.class);

        var violations = Validation.buildDefaultValidatorFactory().getValidator().validate(request);

        assertThat(violations).extracting(v -> v.getMessage()).contains("O custo não pode ser negativo.");
    }
}
