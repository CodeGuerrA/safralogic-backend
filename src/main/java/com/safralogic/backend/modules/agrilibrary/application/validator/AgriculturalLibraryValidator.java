package com.safralogic.backend.modules.agrilibrary.application.validator;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;

@Component
public class AgriculturalLibraryValidator {

    public void validateCreation(AgriculturalLibrary entity) {
        // As validações de nulos e tamanhos são feitas pelo Bean Validation no DTO,
        // mas aqui poderiam entrar regras de negócio complexas, como unicidade de nome
        // por produtor (se for um requisito futuro).
        // Por ora, regras simples já foram atendidas nas bordas.
    }

    public void validateUpdate(AgriculturalLibrary existing, AgriculturalLibrary updated) {
        // Validações adicionais de negócio para atualização.
    }
}
