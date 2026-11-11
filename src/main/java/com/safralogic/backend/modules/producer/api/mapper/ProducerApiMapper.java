package com.safralogic.backend.modules.producer.api.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.producer.api.dto.response.ProducerResponse;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.application.service.DocumentHashingUtil;

/**
 * API MAPPER: Converte entre o Domínio (regras de negócio) e o Mundo Externo
 * (JSON/DTOs).
 * Protege o domínio de mudanças na API.
 *
 * O campo document é retornado mascarado por conformidade com LGPD —
 * o hash armazenado nunca é exposto na API.
 */
@Mapper(componentModel = "spring", imports = DocumentHashingUtil.class)
public interface ProducerApiMapper {

    /**
     * Converte entidade Producer para DTO de resposta.
     * O documento é mascarado (ex: "***.***.***-**") ao invés de exibir o hash.
     *
     * @param producer entidade de domínio
     * @return DTO de resposta para a API
     */
    @Mapping(target = "document", expression = "java(DocumentHashingUtil.mask(producer.getDocumentType()))")
    ProducerResponse toResponse(Producer producer);
}
