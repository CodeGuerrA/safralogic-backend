package com.safralogic.backend.modules.farm.api.dto.response;

import java.time.LocalDateTime;

import com.safralogic.backend.shared.sync.Versioned;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * DTO de resposta com dados da fazenda.
 */
public record FarmResponse(

        @Schema(description = "ID da fazenda", example = "1") Long id,

        @Schema(description = "Nome da fazenda", example = "Fazenda Boa Vista") String name,

        @Schema(description = "Cidade onde a fazenda está localizada", example = "Uberlândia") String city,

        @Schema(description = "Estado (UF) onde a fazenda está localizada", example = "MG") String state,

        @Schema(description = "ID do produtor dono da fazenda", example = "1") Long producerId,

        @Schema(description = "Quantidade de talhões na fazenda", example = "3") Integer fieldCount,

        @Schema(description = "Latitude da fazenda em graus decimais", example = "-13.452134") Double latitude,

        @Schema(description = "Longitude da fazenda em graus decimais", example = "-56.089201") Double longitude,

        @Schema(description = "Data de criação") LocalDateTime createdAt,

        @Schema(description = "Data da última atualização") LocalDateTime updatedAt) implements Versioned {
}
