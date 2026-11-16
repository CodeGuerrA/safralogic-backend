package com.safralogic.backend.modules.operation.api.dto.request;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.operation.domain.enums.OperationType;

/**
 * operations.area and estimated_yield are numeric(10,2) and grain_moisture is
 * numeric(5,2). Values beyond the column must be refused with a 400 at the DTO.
 */
class OperationRequestNumericLimitsTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private Set<String> createMessages(BigDecimal area, BigDecimal yield, BigDecimal moisture) {
        CreateOperationRequest request = new CreateOperationRequest(1L, 1L, OperationType.HARVESTING, null,
                LocalDate.now(), LocalTime.NOON, area, null, null, null, null, null, yield, moisture, null, null,
                null, null);
        return validator.validate(request).stream().map(ConstraintViolation::getMessage)
                .collect(Collectors.toSet());
    }

    private Set<String> updateMessages(BigDecimal area, BigDecimal yield, BigDecimal moisture) {
        UpdateOperationRequest request = new UpdateOperationRequest(1L, 1L, OperationType.HARVESTING, null,
                LocalDate.now(), LocalTime.NOON, area, null, null, null, null, null, yield, moisture, null, null, null);
        return validator.validate(request).stream().map(ConstraintViolation::getMessage)
                .collect(Collectors.toSet());
    }

    @Test
    void should_RefuseAreaYieldAndMoistureAboveTheColumn_when_Creating() {
        assertThat(createMessages(new BigDecimal("100000000"), new BigDecimal("100000000"), new BigDecimal("1000")))
                .containsExactlyInAnyOrder(
                        "A área da operação é grande demais. O máximo é 99.999.999,99 ha.",
                        "A produtividade estimada é grande demais. O máximo é 99.999.999,99.",
                        "A umidade do grão é grande demais. O máximo é 999,99%.");
    }

    @Test
    void should_RefuseAreaYieldAndMoistureAboveTheColumn_when_Updating() {
        assertThat(updateMessages(new BigDecimal("100000000"), new BigDecimal("100000000"), new BigDecimal("1000")))
                .hasSize(3);
    }

    @Test
    void should_AcceptValuesAtTheColumnLimit() {
        assertThat(createMessages(new BigDecimal("99999999.99"), new BigDecimal("99999999.99"),
                new BigDecimal("999.99"))).isEmpty();
        assertThat(createMessages(new BigDecimal("150.0"), new BigDecimal("60.5"), new BigDecimal("13.5")))
                .isEmpty();
    }

    private Set<String> costMessages(BigDecimal cost) {
        CreateOperationRequest create = new CreateOperationRequest(1L, 1L, OperationType.SPRAYING, null,
                LocalDate.now(), LocalTime.NOON, BigDecimal.ONE, null, null, null, null, null, null, null, null,
                null, null, cost);
        UpdateOperationRequest update = new UpdateOperationRequest(1L, 1L, OperationType.SPRAYING, null,
                LocalDate.now(), LocalTime.NOON, BigDecimal.ONE, null, null, null, null, null, null, null, null,
                null, new CostValue(cost));
        Set<String> createMessages = validator.validate(create).stream().map(ConstraintViolation::getMessage)
                .collect(Collectors.toSet());
        Set<String> updateMessages = validator.validate(update).stream().map(ConstraintViolation::getMessage)
                .collect(Collectors.toSet());
        assertThat(updateMessages).isEqualTo(createMessages);
        return createMessages;
    }

    @Test
    void should_AcceptCostAbsentZeroOrAtTheColumnLimit() {
        // operations.cost é numeric(12,2): R$ com centavos, até 9.999.999.999,99.
        assertThat(costMessages(null)).isEmpty();
        assertThat(costMessages(BigDecimal.ZERO)).isEmpty();
        assertThat(costMessages(new BigDecimal("1533.95"))).isEmpty();
        assertThat(costMessages(new BigDecimal("9999999999.99"))).isEmpty();
    }

    @Test
    void should_RefuseNegativeCost() {
        assertThat(costMessages(new BigDecimal("-0.01"))).containsExactly("O custo não pode ser negativo.");
    }

    @Test
    void should_RefuseCostAboveTheColumnOrWithMoreThanTwoDecimals() {
        assertThat(costMessages(new BigDecimal("10000000000.00")))
                .containsExactly("O custo deve ter até 10 dígitos inteiros e 2 casas decimais (centavos).");
        assertThat(costMessages(new BigDecimal("10.005")))
                .containsExactly("O custo deve ter até 10 dígitos inteiros e 2 casas decimais (centavos).");
    }
}
