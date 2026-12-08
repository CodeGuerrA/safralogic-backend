package com.safralogic.backend.modules.producer.application.validator;

import java.util.Optional;
import java.util.regex.Pattern;

import org.hibernate.validator.constraints.br.CNPJ;
import org.hibernate.validator.constraints.br.CPF;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.producer.application.facade.DocumentNumberCheck;
import com.safralogic.backend.modules.producer.domain.dto.response.ValidDocument;
import com.safralogic.backend.modules.producer.domain.enums.DocumentType;

import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;

/**
 * O dígito verificador fica com o Hibernate Validator, o mesmo {@code @CPF}/{@code @CNPJ} do
 * {@code CreateProducerRequest}: aqui só se escolhe a anotação pela quantidade de dígitos.
 */
@Component
@RequiredArgsConstructor
public class DocumentNumberValidator implements DocumentNumberCheck {

    private static final int CPF_DIGITS = 11;
    private static final int CNPJ_DIGITS = 14;

    /** Dígitos e a pontuação de quem digita CPF/CNPJ; o teto barra texto enorme antes de qualquer conta. */
    private static final Pattern TYPED_DOCUMENT = Pattern.compile("[\\d.\\-/\\s]{11,32}");

    private final Validator validator;

    /** Só o suporte das anotações: a regra é a do Hibernate Validator, a mesma do cadastro pela tela. */
    private record Numbers(@CPF String cpf, @CNPJ String cnpj) {
    }

    @Override
    public Optional<ValidDocument> parse(String document) {
        if (document == null || !TYPED_DOCUMENT.matcher(document.strip()).matches()) {
            return Optional.empty();
        }
        String digits = document.replaceAll("\\D", "");
        if (digits.length() == CPF_DIGITS && passes("cpf", digits)) {
            return Optional.of(new ValidDocument(digits, DocumentType.CPF));
        }
        if (digits.length() == CNPJ_DIGITS && passes("cnpj", digits)) {
            return Optional.of(new ValidDocument(digits, DocumentType.CNPJ));
        }
        return Optional.empty();
    }

    private boolean passes(String property, String digits) {
        return validator.validateValue(Numbers.class, property, digits).isEmpty();
    }
}
