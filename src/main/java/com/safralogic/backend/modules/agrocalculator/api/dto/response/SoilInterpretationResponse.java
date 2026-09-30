package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import java.math.BigDecimal;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.model.AttributeInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilInterpretation;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Classes de interpretação de uma camada do laudo pelo manual da região da fazenda")
public record SoilInterpretationResponse(
        @Schema(description = "Região da fazenda", example = "CERRADO") String region,
        @Schema(description = "Nome completo do manual da região; nulo sem região",
                example = "Cerrado: correção do solo e adubação, 2ª ed. (Sousa & Lobato, eds.; Embrapa Informação Tecnológica, 2004)") String manual,
        List<AttributeResponse> attributes) {

    public record AttributeResponse(
            @Schema(example = "POTASSIUM") String attribute,
            @Schema(example = "Potássio (K)") String label,
            @Schema(description = "AVAILABLE ou NOT_AVAILABLE", example = "AVAILABLE") String status,
            @Schema(description = "Valor comparado com a tabela, na unidade dela", example = "94") BigDecimal value,
            @Schema(example = "MG_DM3") String unit,
            @Schema(example = "mg/dm³") String unitSymbol,
            @Schema(description = "Nome da classe como o manual escreve", example = "Alto") String className,
            @Schema(description = "Posição na escala, a partir de 1", example = "4") Integer position,
            @Schema(description = "Classes da tabela, em ordem") List<String> scale,
            @Schema(example = "Sousa & Lobato (2004), Cerrado: correção do solo e adubação, Anexo 6, Tabela 12") String source,
            @Schema(description = "O que foi assumido para classificar") List<String> assumptions,
            @Schema(description = "Por que não há classe") String reason) {

        static AttributeResponse from(AttributeInterpretation item) {
            return new AttributeResponse(item.attribute().name(), item.attribute().getLabel(), item.status().name(),
                    item.value(), item.unit() == null ? null : item.unit().name(),
                    item.unit() == null ? null : item.unit().getSymbol(), item.className(), item.position(),
                    item.scale(), item.source(), item.assumptions(), item.reason());
        }
    }

    public static SoilInterpretationResponse from(SoilInterpretation interpretation) {
        return new SoilInterpretationResponse(interpretation.region().name(), interpretation.manual(),
                interpretation.attributes().stream().map(AttributeResponse::from).toList());
    }
}
