package com.safralogic.backend.modules.farm.api.mapper;

import org.mapstruct.Mapper;

import com.safralogic.backend.modules.farm.api.dto.response.FarmResponse;
import com.safralogic.backend.modules.farm.domain.entity.Farm;

/**
 * API MAPPER: Converte entre o Domínio (regras de negócio) e o Mundo Externo
 * (JSON/DTOs).
 * Protege o domínio de mudanças na API.
 * Gerado automaticamente pelo MapStruct em tempo de compilação.
 */
@Mapper(componentModel = "spring")
public interface FarmApiMapper {

    /**
     * Converte entidade Farm para DTO de resposta.
     *
     * @param farm entidade de domínio
     * @return DTO de resposta para a API
     */
    FarmResponse toResponse(Farm farm);
}
