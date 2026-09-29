package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import java.util.Comparator;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Região de manual da UF e os métodos de calagem que o manual dela indica")
public record SoilRegionResponse(
        @Schema(description = "SOUTH, CERRADO, MINAS_GERAIS, SAO_PAULO ou UNDEFINED", example = "CERRADO") String region,
        @Schema(description = "Método de calagem padrão do manual da região; ausente quando a região é indefinida", example = "LIMING_BASE_SATURATION") String limingMethod,
        @Schema(description = "Todos os métodos de calagem que o manual da região indica, o padrão primeiro; vazio quando a região é indefinida", example = "[\"LIMING_BASE_SATURATION\", \"LIMING_ALUMINUM_CALCIUM_MAGNESIUM\"]") List<String> acceptedLimingMethods) {

    public static SoilRegionResponse from(SoilRegion region) {
        AgronomicMethod defaultMethod = region.getLimingMethod();
        List<String> accepted = region.getAcceptedLimingMethods().stream()
                // Set não tem ordem: o padrão vai primeiro e os demais seguem a ordem do enum.
                .sorted(Comparator.comparing((AgronomicMethod method) -> method != defaultMethod)
                        .thenComparing(Comparator.naturalOrder()))
                .map(AgronomicMethod::name)
                .toList();
        return new SoilRegionResponse(region.name(), defaultMethod == null ? null : defaultMethod.name(), accepted);
    }
}
