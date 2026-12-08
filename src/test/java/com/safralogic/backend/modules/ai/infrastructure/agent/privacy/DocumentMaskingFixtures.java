package com.safralogic.backend.modules.ai.infrastructure.agent.privacy;

import com.safralogic.backend.modules.producer.application.facade.DocumentNumberCheck;
import com.safralogic.backend.modules.producer.application.validator.DocumentNumberValidator;

import jakarta.validation.Validation;

/** Apoio dos testes: a conferência real do CPF/CNPJ (Hibernate Validator) e o advisor que a usa, sem Spring. */
public final class DocumentMaskingFixtures {

    private static final DocumentNumberCheck DOCUMENT_CHECK = new DocumentNumberValidator(
            Validation.buildDefaultValidatorFactory().getValidator());

    private DocumentMaskingFixtures() {
    }

    public static DocumentNumberCheck documentCheck() {
        return DOCUMENT_CHECK;
    }

    public static DocumentMaskingAdvisor advisor() {
        return new DocumentMaskingAdvisor(DOCUMENT_CHECK);
    }
}
