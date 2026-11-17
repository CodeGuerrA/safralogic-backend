package com.safralogic.backend.modules.zarc.domain.model;

/**
 * Risco de perda do plantio num decêndio, como a Tábua de Risco do MAPA o publica: 20%, 30% ou 40%.
 * {@link #NONE} é o decêndio sem indicação de plantio (valor 0 na tábua): plantar ali fica fora do zoneamento.
 */
public enum RiskLevel {
    NONE(0),
    RISK_20(20),
    RISK_30(30),
    RISK_40(40);

    private final int percent;

    RiskLevel(int percent) {
        this.percent = percent;
    }

    public int percent() {
        return percent;
    }

    /** Dígito guardado na coluna de riscos: 0, 2, 3 ou 4 (dezenas de por cento). */
    public char storageDigit() {
        return (char) ('0' + percent / 10);
    }

    public static RiskLevel fromPercent(int percent) {
        for (RiskLevel level : values()) {
            if (level.percent == percent) {
                return level;
            }
        }
        throw new IllegalArgumentException("Risco ZARC desconhecido: " + percent);
    }

    public static RiskLevel fromStorageDigit(char digit) {
        return fromPercent((digit - '0') * 10);
    }
}
