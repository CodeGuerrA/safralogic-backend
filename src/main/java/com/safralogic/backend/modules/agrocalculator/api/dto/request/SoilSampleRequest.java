package com.safralogic.backend.modules.agrocalculator.api.dto.request;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.PotassiumUnit;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Teores trocáveis da camada arável, como saem do laudo do laboratório.
 */
@Schema(description = "Teores trocáveis da camada arável (0-20 cm) informados pelo laudo")
public record SoilSampleRequest(

        @Schema(description = "Cálcio trocável", example = "2.5") @NotNull(message = "O teor de cálcio é obrigatório") @DecimalMin(value = "0.0", message = "O teor de cálcio não pode ser negativo") BigDecimal calcium,

        @Schema(description = "Magnésio trocável", example = "1.2") @NotNull(message = "O teor de magnésio é obrigatório") @DecimalMin(value = "0.0", message = "O teor de magnésio não pode ser negativo") BigDecimal magnesium,

        @Schema(description = "Potássio trocável", example = "0.3") @NotNull(message = "O teor de potássio é obrigatório") @DecimalMin(value = "0.0", message = "O teor de potássio não pode ser negativo") BigDecimal potassium,

        @Schema(description = "Sódio trocável (opcional, entra na soma de bases quando informado)", example = "0.0", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @DecimalMin(value = "0.0", message = "O teor de sódio não pode ser negativo") BigDecimal sodium,

        @Schema(description = "Alumínio trocável (opcional: laudos que determinam H+Al em conjunto não o informam)", example = "0.4", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @DecimalMin(value = "0.0", message = "O teor de alumínio não pode ser negativo") BigDecimal aluminum,

        @Schema(description = "Acidez potencial (H+Al)", example = "6.0") @NotNull(message = "A acidez potencial (H+Al) é obrigatória") @DecimalMin(value = "0.0", message = "A acidez potencial não pode ser negativa") BigDecimal potentialAcidity,

        @Schema(description = "Unidade dos teores informados", example = "CMOLC_DM3") @NotNull(message = "A unidade dos teores é obrigatória") CationUnit unit,

        @Schema(description = "Unidade do potássio (opcional). Laudos de MG e do Cerrado trazem o K em mg/dm³; ausente vale a unidade dos demais teores", example = "MG_DM3", requiredMode = Schema.RequiredMode.NOT_REQUIRED) PotassiumUnit potassiumUnit) {

    /** Pedido sem unidade própria do potássio: ele segue a unidade dos demais teores. */
    public SoilSampleRequest(BigDecimal calcium, BigDecimal magnesium, BigDecimal potassium, BigDecimal sodium,
            BigDecimal aluminum, BigDecimal potentialAcidity, CationUnit unit) {
        this(calcium, magnesium, potassium, sodium, aluminum, potentialAcidity, unit, null);
    }

    public SoilSample toDomain() {
        return SoilSample.ofManualEntry(calcium, magnesium, potassium, potassiumUnit, sodium, aluminum,
                potentialAcidity, unit);
    }
}
