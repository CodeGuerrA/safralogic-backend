package com.safralogic.backend.modules.agrilibrary.api.dto.request;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;

import io.swagger.v3.oas.annotations.media.Schema;

public record AgriculturalLibraryRequest(

                @Schema(description = "Nome do item na biblioteca", example = "Ferrugem Asiática") @NotBlank(message = "O nome do item é obrigatório") @Size(max = 255, message = "O nome do item deve ter no máximo 255 caracteres") String name,

                @Schema(description = "Tipo do item", example = "DISEASE") @NotNull(message = "O tipo do item é obrigatório") AgriculturalLibraryType type,

                @Schema(description = "Identificador de envio gerado pelo app (UUID), opcional, só na criação. Reenviar o mesmo valor não cria outro item: devolve o já criado, com a mesma resposta da primeira vez. Vale por usuário; se o item for de outro tipo ou nome, 409.") UUID clientRequestId) {
}
