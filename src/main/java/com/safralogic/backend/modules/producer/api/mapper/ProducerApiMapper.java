package com.safralogic.backend.modules.producer.api.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.producer.api.dto.response.ProducerResponse;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.DocumentType;

/**
 * API MAPPER: Converte entre o Domínio (regras de negócio) e o Mundo Externo
 * (JSON/DTOs).
 * Protege o domínio de mudanças na API.
 *
 * O campo document é retornado mascarado por conformidade com LGPD —
 * o hash armazenado nunca é exposto na API.
 */
@Mapper(componentModel = "spring")
public interface ProducerApiMapper {

    /**
     * Converte entidade Producer para DTO de resposta.
     * O documento é mascarado (ex: "***.***.***-**") ao invés de exibir o hash.
     *
     * @param producer entidade de domínio
     * @return DTO de resposta para a API
     */
    @Mapping(target = "document", expression = "java(maskDocument(producer.getDocumentType()))")
    ProducerResponse toResponse(Producer producer);

    default String maskDocument(DocumentType documentType) {
        return documentType == DocumentType.CPF ? "***.***.***-**" : "**.***.***/****..**";
    }
}
