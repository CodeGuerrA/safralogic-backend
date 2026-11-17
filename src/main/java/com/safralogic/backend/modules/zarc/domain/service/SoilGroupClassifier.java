package com.safralogic.backend.modules.zarc.domain.service;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

import com.safralogic.backend.modules.zarc.domain.model.SoilGroup;
import com.safralogic.backend.modules.zarc.domain.model.SoilTexture;

/**
 * Classifica o solo do talhão nos grupos do ZARC. Regra oficial, nos dois sistemas que a Tábua de Risco usa:
 *
 * - Tipos 1 a 3, por argila (IN SPA/MAPA nº 2/2021, camada de 0 a 50 cm): tipo 1, mínimo de 10% e menos de 15%;
 *   tipo 2, mínimo de 15% e menos de 35%; tipo 3, 35% ou mais. Abaixo de 10% não há tipo: o solo não é zoneável
 *   por esse sistema.
 * - AD1 a AD6, por água disponível (IN SPA/MAPA nº 1/2022, art. 2º e 3º): AD (mm/cm) estimada pela equação de
 *   pedotransferência da Embrapa com areia total, silte e argila da camada de 0 a 40 cm, e as faixas
 *   0,34, 0,46, 0,61, 0,80, 1,06 e 1,40. Abaixo de 0,34 não há classe.
 *
 * Fonte: https://www.gov.br/agricultura/pt-br/assuntos/riscos-seguro/programa-nacional-de-zoneamento-agricola-de-risco-climatico/documentos/InstruoNormativa_n_1_de_21_de_junho_de2022_V2.pdf
 * (texto lido em 16/11/2026). Exemplo oficial da Nota do MAPA: areia 26, silte 38, argila 36 dá AD 1,28, AD5.
 */
public final class SoilGroupClassifier {

    private SoilGroupClassifier() {
    }

    /**
     * As frações somam 100% no laudo. Aceita-se 3 pontos de diferença por arredondamento: cada fração é
     * arredondada sozinha (e o laboratório pode imprimir uma casa a menos que a outra), então a soma pode dar 97 a
     * 103. Mais que isso é erro de digitação ou de extração, e a classe AD não é calculada. A tolerância é escolha
     * nossa (era 2 pontos até 17/11/2026); a IN não a define.
     */
    private static final double SUM_TOLERANCE = 3.0;
    /** Menor argila com tipo (IN SPA/MAPA nº 2/2021) e menor AD com classe (IN SPA/MAPA nº 1/2022, art. 2º). */
    private static final double MINIMUM_CLAY_PERCENT = 10;
    private static final double MINIMUM_AVAILABLE_WATER = 0.34;

    /** Os grupos possíveis do talhão: o tipo por argila e a classe AD, quando as frações dão. */
    public static Set<SoilGroup> classify(SoilTexture texture) {
        Set<SoilGroup> groups = new LinkedHashSet<>();
        if (texture == null) {
            return groups;
        }
        byClay(texture.clayForTypes()).ifPresent(groups::add);
        if (texture.hasAllFractions()) {
            byAvailableWater(texture).ifPresent(groups::add);
        }
        return groups;
    }

    /**
     * O solo é arenoso demais para ter tipo ou classe: argila abaixo de 10% (sem tipo) ou AD abaixo de 0,34 mm/cm
     * (sem classe). Falta de dado não é isso: sem argila a resposta é falso e o laudo é que está incompleto.
     */
    public static boolean isNotZonable(SoilTexture texture) {
        if (texture == null) {
            return false;
        }
        BigDecimal typeClay = texture.clayForTypes();
        if (typeClay != null && typeClay.doubleValue() < MINIMUM_CLAY_PERCENT) {
            return true;
        }
        return texture.hasAllFractions() && fractionsSumToHundred(texture)
                && availableWater(texture.sand().doubleValue(), texture.silt().doubleValue(),
                        texture.clay().doubleValue()) < MINIMUM_AVAILABLE_WATER;
    }

    public static Optional<SoilGroup> byClay(BigDecimal clay) {
        if (clay == null) {
            return Optional.empty();
        }
        double value = clay.doubleValue();
        if (value < MINIMUM_CLAY_PERCENT) {
            return Optional.empty();
        }
        if (value < 15) {
            return Optional.of(SoilGroup.TYPE_1);
        }
        return Optional.of(value < 35 ? SoilGroup.TYPE_2 : SoilGroup.TYPE_3);
    }

    public static Optional<SoilGroup> byAvailableWater(SoilTexture texture) {
        double sand = texture.sand().doubleValue();
        double silt = texture.silt().doubleValue();
        double clay = texture.clay().doubleValue();
        if (!fractionsSumToHundred(texture)) {
            return Optional.empty();
        }
        double ad = availableWater(sand, silt, clay);
        if (Double.isNaN(ad) || ad < MINIMUM_AVAILABLE_WATER) {
            return Optional.empty();
        }
        if (ad < 0.46) {
            return Optional.of(SoilGroup.AD1);
        }
        if (ad < 0.61) {
            return Optional.of(SoilGroup.AD2);
        }
        if (ad < 0.80) {
            return Optional.of(SoilGroup.AD3);
        }
        if (ad < 1.06) {
            return Optional.of(SoilGroup.AD4);
        }
        return Optional.of(ad < 1.40 ? SoilGroup.AD5 : SoilGroup.AD6);
    }

    private static boolean fractionsSumToHundred(SoilTexture texture) {
        return fractionsSumToHundred(texture.sand(), texture.silt(), texture.clay());
    }

    /** A regra única de "as três frações fecham 100%": o resolvedor usa a mesma para escolher o laudo que serve. */
    public static boolean fractionsSumToHundred(BigDecimal sand, BigDecimal silt, BigDecimal clay) {
        double sum = sand.doubleValue() + silt.doubleValue() + clay.doubleValue();
        return Math.abs(sum - 100.0) <= SUM_TOLERANCE;
    }

    /** Equação do art. 3º da IN SPA/MAPA nº 1/2022 (redação da IN nº 2/2022), em mm por cm de solo. */
    static double availableWater(double sand, double silt, double clay) {
        double polynomial = -0.02128887 * sand
                + -0.01005814 * silt
                + -0.01901894 * clay
                + 0.0001171219 * sand * silt
                + 0.0002073924 * sand * clay
                + 0.00006118707 * silt * clay
                + -0.000006373789 * sand * silt * clay;
        return Math.pow(1 + 0.3591 * polynomial, 2.78474) * 10;
    }
}
