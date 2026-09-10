package com.safralogic.backend.modules.soilanalysis.domain.dto;

import java.util.List;

/** O laudo inteiro, como o modelo leu. */
public record ExtractedSoilReport(
        String labName,
        String reportDate,
        String protocol,
        List<ExtractedLayer> layers) {
}
