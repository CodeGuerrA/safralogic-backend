package com.safralogic.backend.modules.user.domain.service;

/**
 * Domain Service para normalização de nomes.
 * Aplica Title Case: primeira letra maiúscula, restante minúscula.
 *
 * Código puro Java, sem dependências de frameworks.
 */
public class NameNormalizer {

    /**
     * Converte um nome para Title Case.
     * Ex: "LUCAS" → "Lucas", "filho" → "Filho"
     *
     * @param value nome a ser normalizado (pode ser null)
     * @return nome em Title Case, ou string vazia se null
     */
    public String toTitleCase(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }

        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return "";
        }

        return trimmed.substring(0, 1).toUpperCase()
                + trimmed.substring(1).toLowerCase();
    }
}
