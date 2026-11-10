package com.safralogic.backend.modules.visit.api.dto.request;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

/** visits.title é varchar(255): título maior tem de dar 400 no DTO, não 500 no banco. */
class VisitRequestTextLimitsTest {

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

    private static final String MESSAGE = "O título deve ter no máximo 255 caracteres";

    @Test
    void should_RefuseTitleAbove255Characters_when_Creating() {
        CreateVisitRequest request = new CreateVisitRequest(TOO_LONG, LocalDate.now(), null, null, null, null, null);

        assertThat(violations(request)).containsEntry("title", MESSAGE);
    }

    @Test
    void should_RefuseTitleAbove255Characters_when_Updating() {
        UpdateVisitRequest request = new UpdateVisitRequest(TOO_LONG, "d", "a", "p", null, null);

        assertThat(violations(request)).containsEntry("title", MESSAGE);
    }
}
