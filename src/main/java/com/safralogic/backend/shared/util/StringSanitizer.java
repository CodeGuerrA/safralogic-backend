package com.safralogic.backend.shared.util;

import java.text.Normalizer;

import org.springframework.stereotype.Component;

/**
 * Sanitizador de strings para remover caracteres especiais e diacriticos.
 *
 * Processo de sanitizacao:
 * 1. Remove espacos no inicio e fim (trim)
 * 2. Normaliza para NFD (Canonical Decomposition) - separa caracteres base de
 * seus diacriticos
 * Ex: "e" (U+00E9) vira "e" (U+0065) + acento agudo (U+0301)
 * 3. Remove todos os diacriticos (marcas combinantes Unicode - categoria M)
 * Ex: "Joao" vira "Joao"
 * 4. Remove todos os caracteres nao alfanumericos
 * Ex: "Maria-Clara" vira "MariaClara"
 *
 * Usado principalmente para gerar usernames a partir de nomes.
 */
@Component
public class StringSanitizer {

    private static final String DIACRITICS_PATTERN = "\\p{M}";
    private static final String NON_ALPHANUMERIC_PATTERN = "[^a-zA-Z0-9]";

    /**
     * Sanitiza uma string removendo diacriticos e caracteres especiais.
     *
     * @param value string a ser sanitizada (pode ser null)
     * @return string sanitizada contendo apenas caracteres alfanumericos,
     *         ou string vazia se o valor for null
     */
    public String sanitize(String value) {
        if (value == null) {
            return "";
        }

        String trimmed = value.trim();
        String normalized = Normalizer.normalize(trimmed, Normalizer.Form.NFD);
        String withoutDiacritics = normalized.replaceAll(DIACRITICS_PATTERN, "");

        return withoutDiacritics.replaceAll(NON_ALPHANUMERIC_PATTERN, "");
    }
}
