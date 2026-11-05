package com.safralogic.backend.modules.producer.api.dto.response;

import java.time.LocalDateTime;

import com.safralogic.backend.modules.producer.domain.enums.DocumentType;

import com.safralogic.backend.shared.sync.Versioned;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * DTO de resposta com dados do produtor.
 */
public record ProducerResponse(

        @Schema(description = "ID do produtor", example = "1") Long id,

        @Schema(description = "Nome do produtor", example = "João da Silva") String name,

        @Schema(description = "Email do produtor", example = "joao.silva@email.com") String email,

        @Schema(description = "WhatsApp do produtor", example = "(34) 99999-8888") String whatsapp,

        @Schema(description = "Documento do produtor", example = "123.456.789-00") String document,

        @Schema(description = "Tipo de documento", example = "CPF") DocumentType documentType,

        @Schema(description = "Data de criação") LocalDateTime createdAt,

        @Schema(description = "Quantidade de propriedades", example = "2") Integer farmCount,

        @Schema(description = "Data da última atualização") LocalDateTime updatedAt) implements Versioned {
}
