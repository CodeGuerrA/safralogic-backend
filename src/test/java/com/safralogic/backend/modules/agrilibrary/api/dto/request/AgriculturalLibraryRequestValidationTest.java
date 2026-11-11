package com.safralogic.backend.modules.agrilibrary.api.dto.request;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

/** As mensagens de validação chegam ao usuário do app: em português do Brasil. */
class AgriculturalLibraryRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private List<String> messages(AgriculturalLibraryRequest request) {
        return validator.validate(request).stream().map(v -> v.getMessage()).sorted().toList();
    }

    @Test
    void validRequest_hasNoViolations() {
        assertThat(messages(new AgriculturalLibraryRequest("Ferrugem Asiática", AgriculturalLibraryType.DISEASE, null)))
                .isEmpty();
    }

    @Test
    void blankName_isRefusedInPortuguese() {
        assertThat(messages(new AgriculturalLibraryRequest(" ", AgriculturalLibraryType.DISEASE, null)))
                .containsExactly("O nome do item é obrigatório");
    }

    @Test
    void nameLongerThan255_isRefusedInPortuguese() {
        assertThat(messages(new AgriculturalLibraryRequest("x".repeat(256), AgriculturalLibraryType.DISEASE, null)))
                .containsExactly("O nome do item deve ter no máximo 255 caracteres");
    }

    @Test
    void nameOf255_isAccepted() {
        assertThat(messages(new AgriculturalLibraryRequest("x".repeat(255), AgriculturalLibraryType.DISEASE, null)))
                .isEmpty();
    }

    @Test
    void missingType_isRefusedInPortuguese() {
        assertThat(messages(new AgriculturalLibraryRequest("Ferrugem", null, null)))
                .containsExactly("O tipo do item é obrigatório");
    }
}
