package com.safralogic.backend.modules.farm.api.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/**
 * DTO de requisição para criação de fazenda.
 */
public record CreateFarmRequest(

        @Schema(description = "Nome da fazenda", example = "Fazenda Boa Vista") @NotBlank(message = "O nome da fazenda é obrigatório") @Size(min = 2, max = 100, message = "O nome deve ter entre 2 e 100 caracteres") String name,

        @Schema(description = "Cidade onde a fazenda está localizada", example = "Uberlândia") @NotBlank(message = "A cidade é obrigatória") @Size(min = 2, max = 100, message = "A cidade deve ter entre 2 e 100 caracteres") String city,

        @Schema(description = "Estado (UF) onde a fazenda está localizada", example = "MG") @NotBlank(message = "O estado é obrigatório") @Pattern(regexp = "^[A-Z]{2}$", message = "O estado deve ser uma UF válida com 2 letras maiúsculas") String state,

        @Schema(description = "ID do produtor dono da fazenda", example = "1") @NotNull(message = "O ID do produtor é obrigatório") Long producerId,

        @Schema(description = "Identificador de envio gerado pelo app (UUID), opcional. Reenviar o mesmo valor não cria outra fazenda: devolve a já criada, com a mesma resposta da primeira vez. Vale por usuário; em outro produtor responde 409.") UUID clientRequestId) {

        /** Forma anterior, sem identificador de envio (cliente web). */
        public CreateFarmRequest(String name, String city, String state, Long producerId) {
                this(name, city, state, producerId, null);
        }
}
