package com.safralogic.backend.modules.agrocalculator.api.dto.request;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.model.LimeApplication;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;

@Schema(description = "Modo de aplicação do calcário; ausente = incorporado a 0-20 cm em área total")
public record LimeApplicationRequest(

        @Schema(description = "Profundidade de incorporação (PF), em cm", example = "30", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @DecimalMin(value = "5", message = "A profundidade de incorporação deve estar entre 5 e 40 cm") @DecimalMax(value = "40", message = "A profundidade de incorporação deve estar entre 5 e 40 cm") BigDecimal incorporationDepthCm,

        @Schema(description = "Superfície coberta pelo calcário (SC), em %", example = "100", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @DecimalMin(value = "1", message = "A superfície coberta deve estar entre 1 e 100 %") @DecimalMax(value = "100", message = "A superfície coberta deve estar entre 1 e 100 %") BigDecimal coveredSurfacePercent) {

    /** Request ausente vira a aplicação de referência dos manuais. */
    public static LimeApplication toDomain(LimeApplicationRequest request) {
        return request == null
                ? LimeApplication.standard()
                : LimeApplication.of(request.incorporationDepthCm(), request.coveredSurfacePercent());
    }
}
