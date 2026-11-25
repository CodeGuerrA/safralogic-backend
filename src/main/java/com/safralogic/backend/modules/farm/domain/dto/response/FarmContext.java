package com.safralogic.backend.modules.farm.domain.dto.response;

/**
 * Fazenda com o dono e o nome do produtor, para quem monta resumo de fora do módulo (talhão, operação) sem
 * associação JPA entre os módulos. Só traz fazenda ativa; o produtor desativado vem sem nome.
 */
public record FarmContext(Long id, String name, String city, String state, String userId, Long producerId,
        String producerName) {
}
