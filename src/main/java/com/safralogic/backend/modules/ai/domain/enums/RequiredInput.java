package com.safralogic.backend.modules.ai.domain.enums;

/**
 * O que a pessoa digita no próprio cartão de Confirmar, porque não pode passar pelo modelo (LGPD). O valor vai do
 * cartão direto ao servidor, no corpo do confirmar.
 */
public enum RequiredInput {
    /** CPF ou CNPJ; o tipo sai da quantidade de dígitos. */
    DOCUMENT
}
