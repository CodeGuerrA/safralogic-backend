package com.safralogic.backend.modules.agrocalculator.domain.model;

/**
 * De onde vieram os teores de um cálculo gravado: o laudo, o laboratório e a camada
 * (CALC-11). É cópia, não referência: o documento do cálculo continua dizendo a origem
 * mesmo que o laudo seja excluído ou relido depois.
 *
 * @param depthFromCm nulo em laudo que não informa a profundidade (comum no Sul)
 * @param sampleLabel identificação da amostra, quando o laudo trabalha por amostra
 */
public record SoilReportOrigin(Long soilAnalysisId, Long layerId, String fileName, String labName,
        Integer depthFromCm, Integer depthToCm, String sampleLabel, Integer rowIndex) {

    /** "laudo.pdf, Laboratório X, camada de 0 a 20 cm" — o que o documento imprime. */
    public String description() {
        StringBuilder text = new StringBuilder(fileName);
        if (labName != null && !labName.isBlank()) {
            text.append(", ").append(labName);
        }
        return text.append(", ").append(layerDescription()).toString();
    }

    private String layerDescription() {
        if (depthFromCm != null && depthToCm != null) {
            return "camada de " + depthFromCm + " a " + depthToCm + " cm";
        }
        if (sampleLabel != null && !sampleLabel.isBlank()) {
            return "amostra " + sampleLabel;
        }
        return "linha " + (rowIndex == null ? "?" : rowIndex + 1) + " do laudo";
    }
}
