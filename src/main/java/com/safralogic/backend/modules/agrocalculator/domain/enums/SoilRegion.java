package com.safralogic.backend.modules.agrocalculator.domain.enums;

import java.util.Set;

import lombok.Getter;

/**
 * Região agronômica da propriedade, derivada da UF.
 *
 * Existe porque o método de calagem NÃO é o mesmo no país inteiro: o RS e SC
 * indicam calcário pelo índice SMP, enquanto o Cerrado e o Sudeste usam a
 * saturação por bases. Aplicar o método de uma região a um solo de outra
 * produz um número que parece certo e não é — e o agrônomo não tem como
 * perceber, porque a resposta cita um manual de verdade.
 */
@Getter
public enum SoilRegion {

    /** RS e SC: rede ROLAS, Manual de Adubação e de Calagem RS/SC. */
    SOUTH(AgronomicMethod.LIMING_SMP_INDEX,
            "No RS e em SC a indicação oficial de calcário é pelo índice SMP "
                    + "(Manual de Adubação e de Calagem RS/SC), não pela saturação por bases."),

    /** Cerrado: saturação por bases, manuais da Embrapa Cerrados. */
    CERRADO(AgronomicMethod.LIMING_BASE_SATURATION, Warnings.BASE_SATURATION_REGION),

    /**
     * SP: Boletim 100 (IAC). Calagem pela saturação por bases, como no Cerrado,
     * mas o gesso segue outro critério de indicação e outra dose — por isso não
     * é CERRADO, e a dose da Circular Técnica 32 sai com aviso.
     */
    SAO_PAULO(AgronomicMethod.LIMING_BASE_SATURATION, Warnings.BASE_SATURATION_REGION),

    /** UF ausente ou fora das listas: não dá para afirmar nada. */
    UNDEFINED(null, null);

    /** Classe aninhada: o texto é usado por duas constantes e é inicializado antes delas. */
    private static final class Warnings {
        static final String BASE_SATURATION_REGION =
                "Nesta região a indicação usual de calcário é pela saturação por bases, "
                        + "não pelo índice SMP.";
    }

    private static final Set<String> SOUTH_UFS = Set.of("RS", "SC");
    private static final Set<String> CERRADO_UFS =
            Set.of("MG", "GO", "DF", "MT", "MS", "TO", "BA", "MA", "PI");

    private static final String GYPSUM_WARNING =
            "A dose de gesso segue calibração para os solos do Cerrado "
                    + "(Circular Técnica 32, Embrapa Cerrados) e pode não valer nesta região.";

    private final AgronomicMethod limingMethod;
    private final String mismatchWarning;

    SoilRegion(AgronomicMethod limingMethod, String mismatchWarning) {
        this.limingMethod = limingMethod;
        this.mismatchWarning = mismatchWarning;
    }

    public static SoilRegion ofUf(String uf) {
        if (uf == null || uf.isBlank()) {
            return UNDEFINED;
        }
        String normalizedUf = uf.trim().toUpperCase();
        if (SOUTH_UFS.contains(normalizedUf)) {
            return SOUTH;
        }
        if ("SP".equals(normalizedUf)) {
            return SAO_PAULO;
        }
        return CERRADO_UFS.contains(normalizedUf) ? CERRADO : UNDEFINED;
    }

    /**
     * Aviso a exibir junto do resultado, ou null quando o método aplicado é o
     * da região. Nunca inventa aviso para região desconhecida: sem saber a UF,
     * afirmar que o método está errado seria pior que calar.
     */
    public String methodWarning(AgronomicMethod appliedMethod) {
        if (this == UNDEFINED || appliedMethod == null) {
            return null;
        }
        if (appliedMethod == AgronomicMethod.GYPSUM_CLAY_CONTENT) {
            return this == CERRADO ? null : GYPSUM_WARNING;
        }
        return appliedMethod == limingMethod ? null : mismatchWarning;
    }
}
