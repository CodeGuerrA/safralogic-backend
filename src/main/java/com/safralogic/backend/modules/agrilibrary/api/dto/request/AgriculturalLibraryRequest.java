package com.safralogic.backend.modules.agrilibrary.api.dto.request;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;

import io.swagger.v3.oas.annotations.media.Schema;

public record AgriculturalLibraryRequest(

                @Schema(description = "Nome do item na biblioteca", example = "Ferrugem Asiática") @NotBlank(message = "Name is required") @Size(max = 255, message = "Name must be less than 255 characters") String name,

                @Schema(description = "Tipo do item", example = "DISEASE") @NotNull(message = "Type is required") AgriculturalLibraryType type,

                @Schema(description = "Identificador de envio gerado pelo app (UUID), opcional, só na criação. Reenviar o mesmo valor não cria outro item: devolve o já criado, com a mesma resposta da primeira vez. Vale por usuário; se o item for de outro tipo ou nome, 409.") UUID clientRequestId) {

        /** Forma anterior, sem identificador de envio (cliente web e atualização). */
        public AgriculturalLibraryRequest(String name, AgriculturalLibraryType type) {
                this(name, type, null);
        }
}
