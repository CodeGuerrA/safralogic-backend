package com.safralogic.backend.modules.producer.application.facade;

import java.util.Optional;

import com.safralogic.backend.modules.producer.domain.dto.response.ValidDocument;

/**
 * Confere um CPF ou CNPJ pelo dígito verificador, com a mesma regra do cadastro de produtor (as anotações
 * {@code @CPF} e {@code @CNPJ} do Hibernate Validator). Quem está fora do módulo (o assistente) usa esta porta em vez
 * de repetir a conta do dígito.
 */
@FunctionalInterface
public interface DocumentNumberCheck {

    /**
     * @param document o número como a pessoa digitou, com ou sem pontuação
     * @return os dígitos e o tipo (11 dígitos = CPF, 14 = CNPJ), ou vazio se não é um CPF nem um CNPJ válido
     */
    Optional<ValidDocument> parse(String document);
}
