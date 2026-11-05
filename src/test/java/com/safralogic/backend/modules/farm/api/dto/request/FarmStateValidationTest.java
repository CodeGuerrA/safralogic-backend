package com.safralogic.backend.modules.farm.api.dto.request;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Farm state must be one of the 27 Brazilian federative units. "ZZ" matched the
 * old ^[A-Z]{2}$ pattern and was saved as farms.state=ZZ.
 */
class FarmStateValidationTest {

    private static final List<String> ALL_UFS = List.of("AC", "AL", "AP", "AM", "BA", "CE", "DF", "ES", "GO", "MA",
            "MT", "MS", "MG", "PA", "PB", "PR", "PE", "PI", "RJ", "RN", "RS", "RO", "RR", "SC", "SP", "SE", "TO");

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private Set<ConstraintViolation<CreateFarmRequest>> create(String state) {
        return validator.validate(new CreateFarmRequest("Fazenda Boa Vista", "Uberlândia", state, 1L));
    }

    private Set<ConstraintViolation<UpdateFarmRequest>> update(String state) {
        return validator.validate(new UpdateFarmRequest("Fazenda Boa Vista", "Uberlândia", state));
    }

    @ParameterizedTest
    @ValueSource(strings = { "ZZ", "XX", "AA", "mg", "M", "MGG" })
    void should_RefuseStateThatIsNotARealUf(String state) {
        assertThat(create(state)).isNotEmpty();
        assertThat(update(state)).isNotEmpty();
    }

    @Test
    void should_ExplainWhichStatesAreAccepted() {
        assertThat(create("ZZ")).singleElement()
                .satisfies(v -> assertThat(v.getMessage()).isEqualTo("Informe uma UF válida, como MG ou SP."));
    }

    @Test
    void should_AcceptAll27Ufs() {
        assertThat(ALL_UFS).hasSize(27);
        for (String uf : ALL_UFS) {
            assertThat(create(uf)).as(uf).isEmpty();
            assertThat(update(uf)).as(uf).isEmpty();
        }
    }
}
