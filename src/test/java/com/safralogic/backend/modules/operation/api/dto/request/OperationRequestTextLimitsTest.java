package com.safralogic.backend.modules.operation.api.dto.request;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import com.safralogic.backend.modules.operation.domain.enums.OperationType;

/** equipment, operator, dosage, crop_variety e destination são varchar(255): texto maior dá 400, não 500. */
class OperationRequestTextLimitsTest {

    private static final String TOO_LONG = "x".repeat(256);
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    /** Mensagem de cada campo violado, por nome do campo. */
    private <T> Map<String, String> violations(T request) {
        Map<String, String> result = new TreeMap<>();
        for (ConstraintViolation<T> violation : validator.validate(request)) {
            result.put(violation.getPropertyPath().toString(), violation.getMessage());
        }
        return result;
    }

    private static final Map<String, String> EXPECTED = Map.of(
            "equipment", "O equipamento deve ter no máximo 255 caracteres",
            "operator", "O operador deve ter no máximo 255 caracteres",
            "dosage", "A dosagem deve ter no máximo 255 caracteres",
            "cropVariety", "A variedade deve ter no máximo 255 caracteres",
            "destination", "O destino deve ter no máximo 255 caracteres");

    @Test
    void should_RefuseTextFieldsAbove255Characters_when_Creating() {
        CreateOperationRequest request = new CreateOperationRequest(1L, 1L, OperationType.HARVESTING, null,
                LocalDate.now(), LocalTime.NOON, BigDecimal.TEN, TOO_LONG, TOO_LONG, null, TOO_LONG, TOO_LONG, null,
                null, TOO_LONG, null, null, null);

        assertThat(violations(request)).containsAllEntriesOf(EXPECTED);
    }

    @Test
    void should_RefuseTextFieldsAbove255Characters_when_Updating() {
        UpdateOperationRequest request = new UpdateOperationRequest(1L, 1L, OperationType.HARVESTING, null,
                LocalDate.now(), LocalTime.NOON, BigDecimal.TEN, TOO_LONG, TOO_LONG, null, TOO_LONG, TOO_LONG, null,
                null, TOO_LONG, null, null);

        assertThat(violations(request)).containsAllEntriesOf(EXPECTED);
    }
}
