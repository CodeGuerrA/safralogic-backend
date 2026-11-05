package com.safralogic.backend.modules.field.api.dto.request;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Set;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.junit.jupiter.api.Test;

/**
 * fields.area is numeric(12,4): at most 8 integer digits. Anything above must be
 * refused at the DTO (400 with a clear message) instead of reaching the database
 * and failing with "numeric field overflow" (500).
 */
class FieldRequestAreaValidationTest {

    private static final BigDecimal COLUMN_MAX = new BigDecimal("99999999.9999");
    private static final BigDecimal OVERFLOW = new BigDecimal("99999999999");

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private Set<ConstraintViolation<CreateFieldRequest>> validateCreate(BigDecimal area) {
        return validator.validate(new CreateFieldRequest(1L, "Gleba A", area, "Soja", "Argiloso"));
    }

    private Set<ConstraintViolation<UpdateFieldRequest>> validateUpdate(BigDecimal area) {
        return validator.validate(new UpdateFieldRequest("Gleba A", area, "Soja", "Argiloso"));
    }

    @Test
    void should_RefuseAreaThatOverflowsTheColumn_when_Creating() {
        assertThat(validateCreate(OVERFLOW))
                .singleElement()
                .satisfies(v -> assertThat(v.getMessage()).contains("A área do talhão"));
    }

    @Test
    void should_RefuseAreaThatOverflowsTheColumn_when_Updating() {
        assertThat(validateUpdate(OVERFLOW))
                .singleElement()
                .satisfies(v -> assertThat(v.getMessage()).contains("A área do talhão"));
    }

    @Test
    void should_RefuseValueThatRoundsUpToTheOverflow() {
        assertThat(validateCreate(new BigDecimal("99999999.99999"))).hasSize(1);
    }

    @Test
    void should_AcceptTheColumnLimitAndOrdinaryAreas() {
        assertThat(validateCreate(COLUMN_MAX)).isEmpty();
        assertThat(validateCreate(new BigDecimal("150.5"))).isEmpty();
        assertThat(validateUpdate(new BigDecimal("0.01"))).isEmpty();
    }
}
