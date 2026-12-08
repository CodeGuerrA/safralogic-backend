package com.safralogic.backend.modules.producer.application.validator;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import com.safralogic.backend.modules.producer.application.facade.DocumentNumberCheck;
import com.safralogic.backend.modules.producer.domain.dto.response.ValidDocument;
import com.safralogic.backend.modules.producer.domain.enums.DocumentType;

import jakarta.validation.Validation;

/**
 * O documento digitado no cartão do chat passa pela mesma regra do cadastro pela tela (@CPF/@CNPJ do Hibernate
 * Validator): o tipo sai da quantidade de dígitos, e só os dígitos seguem para a gravação.
 */
class DocumentNumberValidatorTest {

    private final DocumentNumberValidator check = new DocumentNumberValidator(
            Validation.buildDefaultValidatorFactory().getValidator());

    @ParameterizedTest
    @ValueSource(strings = { "529.982.247-25", "52998224725", " 529.982.247-25 " })
    void validCpf_withOrWithoutPunctuation_isTheDigitsAndCpf(String typed) {
        assertThat(check.parse(typed)).contains(new ValidDocument("52998224725", DocumentType.CPF));
    }

    @ParameterizedTest
    @ValueSource(strings = { "11.222.333/0001-81", "11222333000181" })
    void validCnpj_withOrWithoutPunctuation_isTheDigitsAndCnpj(String typed) {
        assertThat(check.parse(typed)).contains(new ValidDocument("11222333000181", DocumentType.CNPJ));
    }

    @ParameterizedTest
    @ValueSource(strings = { "529.982.247-26", "52998224726", "11.222.333/0001-82", "1234567890", "123456789012",
            "abc52998224725", "CPF 529.982.247-25" })
    void wrongCheckDigit_wrongLength_orAnythingButTheNumber_isRejected(String typed) {
        assertThat(check.parse(typed)).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    void missingDocument_isRejected(String typed) {
        assertThat(check.parse(typed)).isEmpty();
    }

    @Test
    void springBean_usesTheValidatorOfSpringBoot_andIsReachedThroughTheFacadePort() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withBean(DocumentNumberValidator.class)
                .run(context -> assertThat(context.getBean(DocumentNumberCheck.class).parse("529.982.247-25"))
                        .contains(new ValidDocument("52998224725", DocumentType.CPF)));
    }

    @Test
    void toString_neverCarriesTheNumber() {
        assertThat(check.parse("52998224725").orElseThrow().toString()).doesNotContain("52998224725");
    }
}
