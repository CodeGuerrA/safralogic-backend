package com.safralogic.backend.modules.field.api.dto.request;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

/** fields.current_crop e soil_type são varchar(255): texto maior tem de dar 400 no DTO, não 500 no banco. */
class FieldRequestTextLimitsTest {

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

    private static final String CROP = "A cultura atual deve ter no máximo 255 caracteres";
    private static final String SOIL = "O tipo de solo deve ter no máximo 255 caracteres";

    @Test
    void should_RefuseCropAndSoilAbove255Characters_when_Creating() {
        CreateFieldRequest request = new CreateFieldRequest(1L, "Gleba A", BigDecimal.TEN, TOO_LONG, TOO_LONG);

        assertThat(violations(request)).containsEntry("currentCrop", CROP).containsEntry("soilType", SOIL);
    }

    @Test
    void should_RefuseCropAndSoilAbove255Characters_when_Updating() {
        UpdateFieldRequest request = new UpdateFieldRequest("Gleba A", BigDecimal.TEN, TOO_LONG, TOO_LONG);

        assertThat(violations(request)).containsEntry("currentCrop", CROP).containsEntry("soilType", SOIL);
    }
}
