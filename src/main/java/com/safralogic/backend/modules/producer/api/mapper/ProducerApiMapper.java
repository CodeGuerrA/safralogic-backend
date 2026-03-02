package com.safralogic.backend.modules.producer.api.mapper;

import org.mapstruct.Mapper;

import com.safralogic.backend.modules.producer.api.dto.response.ProducerResponse;
import com.safralogic.backend.modules.producer.domain.entity.Producer;

/**
 * API MAPPER: Converte entre o Domínio (regras de negócio) e o Mundo Externo
 * (JSON/DTOs).
 * Protege o domínio de mudanças na API.
 */
@Mapper(componentModel = "spring")
public interface ProducerApiMapper {

    /**
     * Converte entidade Producer para DTO de resposta.
     *
     * @param producer entidade de domínio
     * @return DTO de resposta para a API
     */
    ProducerResponse toResponse(Producer producer);
}
