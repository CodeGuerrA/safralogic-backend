package com.safralogic.backend.modules.user.domain.service;

import java.util.List;
import java.util.Optional;

public class UsernameGenerator {

    private static final int INITIAL_SUFFIX = 1;

    /**
     * Gera um nome de usuário único.
     * Regra:
     * 1. Verifica se o `baseUsername` (ex: "carlos.neto") já está em uso na lista
     * `existingUsernames`.
     * 2. Se NÃO estiver em uso (lista vazia ou nome ausente), retorna o próprio
     * `baseUsername`.
     * 3. Se ESTIVER em uso, calcula o próximo sufixo disponível (ex:
     * "carlos.neto2").
     *
     * @param baseUsername      O nome base desejado (ex: "carlos.neto").
     * @param existingUsernames Lista de nomes já existentes no banco que começam
     *                          com o baseUsername.
     * @return Um username único.
     */
    public String generateUniqueUsername(String baseUsername, List<String> existingUsernames) {
        // Verifica se o username gerado (ex: nome.sobrenome) já está em uso na lista.
        // Se não estiver, retorna ele mesmo. Caso contrário, calcula o próximo sufixo.
        if (existingUsernames.isEmpty() || !existingUsernames.contains(baseUsername))
            return baseUsername;

        int nextSuffix = findNextAvailableSuffix(baseUsername, existingUsernames);
        return baseUsername + nextSuffix;
    }

    /**
     * Encontra o maior sufixo numérico já utilizado e retorna o próximo.
     */
    private int findNextAvailableSuffix(String baseUsername, List<String> existingUsernames) {
        int maxExistingSuffix = existingUsernames.stream()
                .map(username -> extractSuffix(username, baseUsername))
                .flatMap(Optional::stream)
                .max(Integer::compareTo)
                .orElse(INITIAL_SUFFIX);

        return maxExistingSuffix + 1;
    }

    /**
     * Extrai o sufixo numérico do username completo, removendo a parte do
     * baseUsername.
     *
     * Exemplo (considerando baseUsername = "carlos.neto"):
     * - "carlos.neto" -> retorna 1 (INITIAL_SUFFIX)
     * - "carlos.neto2" -> retorna 2
     * - "carlos.neto99" -> retorna 99
     * - "carlos.netojr" -> retorna Empty (pois "jr" não é numérico)
     */
    private Optional<Integer> extractSuffix(String username, String baseUsername) {
        if (username.equals(baseUsername))
            return Optional.of(INITIAL_SUFFIX);

        String suffixPart = username.substring(baseUsername.length());
        try {
            return Optional.of(Integer.parseInt(suffixPart));
        } catch (NumberFormatException e) {
            return Optional.empty(); // Ignora sufixos que não são numéricos
        }
    }
}
