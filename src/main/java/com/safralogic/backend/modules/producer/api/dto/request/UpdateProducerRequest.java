package com.safralogic.backend.modules.producer.api.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.safralogic.backend.modules.producer.domain.enums.DocumentType;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * DTO de requisição para atualização de produtor.
 */
public record UpdateProducerRequest(

        @Schema(description = "Nome do produtor", example = "João da Silva Atualizado") @NotBlank(message = "O nome é obrigatório") @Size(min = 2, max = 100, message = "O nome deve ter entre 2 e 100 caracteres") String name,

        @Schema(description = "Email do produtor", example = "joao.novo@email.com") @NotBlank(message = "O email é obrigatório") @Email(message = "O email deve ser válido") String email,

        @Schema(description = "Telefone do produtor", example = "(34) 3333-4444") String phone,

        @Schema(description = "WhatsApp do produtor", example = "(34) 99999-8888") String whatsapp,

        @Schema(description = "Documento (CPF ou CNPJ) do produtor", example = "123.456.789-00") @NotBlank(message = "O documento é obrigatório") String document,

        @Schema(description = "Tipo de documento (CPF ou CNPJ)", example = "CPF") @NotNull(message = "O tipo de documento é obrigatório") DocumentType documentType) {
}
