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
        Integer depthFromCm, Integer depthToCm, String sampleLabel, Integer rowIndex, Boolean crossChecked) {

    /** Origem sem a informação de conferência (gravada antes da INT-02). */
    public SoilReportOrigin(Long soilAnalysisId, Long layerId, String fileName, String labName,
            Integer depthFromCm, Integer depthToCm, String sampleLabel, Integer rowIndex) {
        this(soilAnalysisId, layerId, fileName, labName, depthFromCm, depthToCm, sampleLabel, rowIndex, null);
    }

    /**
     * "laudo.pdf, Laboratório X, camada de 0 a 20 cm" — o que o documento imprime. Camada
     * que o laudo não deixou conferir (sem SB, CTC ou V% impressos) diz isso junto.
     */
    public String description() {
        StringBuilder text = new StringBuilder(fileName);
        if (labName != null && !labName.isBlank()) {
            text.append(", ").append(labName);
        }
        text.append(", ").append(layerDescription());
        if (Boolean.FALSE.equals(crossChecked)) {
            text.append(", teores não conferidos pelos índices do laudo");
        }
        return text.toString();
    }

    private String layerDescription() {
        return describeLayer(depthFromCm, depthToCm, sampleLabel, rowIndex);
    }

    /** Como uma camada do laudo é chamada no documento e no diagnóstico. */
    public static String describeLayer(Integer depthFromCm, Integer depthToCm, String sampleLabel, Integer rowIndex) {
        boolean hasSample = sampleLabel != null && !sampleLabel.isBlank();
        if (depthFromCm != null && depthToCm != null) {
            String layer = "camada de " + depthFromCm + " a " + depthToCm + " cm";
            // Amostra ligada com a camada informada (EXT-09): o número dela continua sendo o nome.
            return hasSample ? "amostra " + sampleLabel + ", " + layer : layer;
        }
        if (hasSample) {
            return "amostra " + sampleLabel;
        }
        return "linha " + (rowIndex == null ? "?" : rowIndex + 1) + " do laudo";
    }
}
