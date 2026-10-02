package com.safralogic.backend.modules.agrocalculator.domain.enums;

import java.util.Map;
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
    /** RS e SC: rede ROLAS, Manual de Calagem e Adubação RS/SC. */
    SOUTH(AgronomicMethod.LIMING_SMP_INDEX, Set.of(AgronomicMethod.LIMING_SMP_INDEX),
            "No RS e em SC a indicação oficial de calcário é pelo índice SMP "
                    + "(Manual de Calagem e Adubação RS/SC).",
            null),
    /** Cerrado: saturação por bases, manuais da Embrapa Cerrados. */
    CERRADO(AgronomicMethod.LIMING_BASE_SATURATION, Set.of(AgronomicMethod.LIMING_BASE_SATURATION),
            Warnings.BASE_SATURATION_REGION, AgronomicMethod.GYPSUM_CLAY_CONTENT),
    /**
     * MG: a 5ª Aproximação (CFSEMG, 1999) indica dois métodos, a saturação por bases
     * e a neutralização do Al com elevação de Ca+Mg; nenhum dos dois leva aviso. O
     * padrão é a saturação por bases, que sai só com o laudo; o outro pede o mt, o X
     * e o P-rem ou a argila. O gesso segue como no Cerrado, sem aviso.
     */
    MINAS_GERAIS(AgronomicMethod.LIMING_BASE_SATURATION,
            Set.of(AgronomicMethod.LIMING_BASE_SATURATION, AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM),
            "Em Minas Gerais a 5ª Aproximação indica calcário pela saturação por bases ou pela "
                    + "neutralização do Al e elevação de Ca+Mg.",
            AgronomicMethod.GYPSUM_CLAY_CONTENT),
    /**
     * SP: Boletim 100 (IAC). Calagem pela saturação por bases, como no Cerrado,
     * mas o gesso segue outro critério de indicação e outra dose (6 x argila em
     * g/kg) — por isso não é CERRADO, e a dose da Circular Técnica 32 sai com aviso.
     */
    SAO_PAULO(AgronomicMethod.LIMING_BASE_SATURATION, Set.of(AgronomicMethod.LIMING_BASE_SATURATION),
            Warnings.BASE_SATURATION_REGION, AgronomicMethod.GYPSUM_BOLETIM_100),
    /** UF ausente ou fora das listas: não dá para afirmar nada. */
    UNDEFINED(null, Set.of(), null, null);

    /** Classe aninhada: o texto é usado por duas constantes e é inicializado antes delas. */
    private static final class Warnings {
        static final String BASE_SATURATION_REGION =
                "Nesta região a indicação usual de calcário é pela saturação por bases.";
    }

    private static final Set<String> SOUTH_UFS = Set.of("RS", "SC");
    private static final Set<String> CERRADO_UFS =
            Set.of("GO", "DF", "MT", "MS", "TO", "BA", "MA", "PI");
    /** Aviso de cada método de gesso quando usado fora da região onde foi calibrado. */
    private static final Map<AgronomicMethod, String> GYPSUM_WARNINGS = Map.of(
            AgronomicMethod.GYPSUM_CLAY_CONTENT,
            "A dose de gesso segue calibração para os solos do Cerrado "
                    + "(Circular Técnica 32, Embrapa Cerrados) e pode não valer nesta região.",
            AgronomicMethod.GYPSUM_BOLETIM_100,
            "A dose de gesso segue o Boletim 100 (IAC), calibrado para os solos de São Paulo, "
                    + "e pode não valer nesta região.");

    /** O método padrão da região: o que a calculadora sugere primeiro. */
    private final AgronomicMethod limingMethod;
    /** Todos os métodos de calagem que o manual da região indica. */
    private final Set<AgronomicMethod> acceptedLimingMethods;
    private final String mismatchWarning;
    /** O método de gesso calibrado para a região; nulo quando nenhum dos disponíveis é. */
    private final AgronomicMethod gypsumMethod;

    SoilRegion(AgronomicMethod limingMethod, Set<AgronomicMethod> acceptedLimingMethods, String mismatchWarning,
            AgronomicMethod gypsumMethod) {
        this.limingMethod = limingMethod;
        this.acceptedLimingMethods = acceptedLimingMethods;
        this.mismatchWarning = mismatchWarning;
        this.gypsumMethod = gypsumMethod;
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
        if ("MG".equals(normalizedUf)) {
            return MINAS_GERAIS;
        }
        return CERRADO_UFS.contains(normalizedUf) ? CERRADO : UNDEFINED;
    }

    /**
     * Aviso a exibir junto do resultado, ou null quando o método aplicado é um
     * dos da região. Nunca inventa aviso para região desconhecida: sem saber a
     * UF, afirmar que o método está errado seria pior que calar.
     */
    public String methodWarning(AgronomicMethod appliedMethod) {
        if (this == UNDEFINED || appliedMethod == null) {
            return null;
        }
        if (GYPSUM_WARNINGS.containsKey(appliedMethod)) {
            return appliedMethod == gypsumMethod ? null : GYPSUM_WARNINGS.get(appliedMethod);
        }
        return acceptedLimingMethods.contains(appliedMethod) ? null : mismatchWarning;
    }
}
