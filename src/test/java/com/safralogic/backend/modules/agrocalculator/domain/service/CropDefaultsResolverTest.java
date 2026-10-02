package com.safralogic.backend.modules.agrocalculator.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.domain.enums.Boletim100GypsumCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CropCycleType;
import com.safralogic.backend.modules.agrocalculator.domain.enums.FieldCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.LimingCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;
import com.safralogic.backend.modules.agrocalculator.domain.enums.TargetPh;
import com.safralogic.backend.modules.agrocalculator.domain.model.CropDefaults;

/**
 * Alvo da calagem e ciclo do gesso pela cultura do talhão (CALC-09). Os oráculos são as
 * linhas das tabelas dos manuais, citadas em cada teste; o PRNT nunca é preenchido.
 */
class CropDefaultsResolverTest {

    private final CropDefaultsResolver resolver = new CropDefaultsResolver();

    /* Tabela 5.1 (RS/SC, 2016, p. 68): "pH 6,0 ... soja, sorgo, tabaco, tomate ... trigo". */
    @Test
    void south_soybean_isPh60_fromTable51() {
        CropDefaults defaults = resolver.resolve(SoilRegion.SOUTH, "Soja");

        assertThat(defaults.crop()).isEqualTo(FieldCrop.SOYBEAN);
        assertThat(defaults.liming().targetPh()).isEqualTo(TargetPh.PH_6_0);
        assertThat(defaults.liming().targetBaseSaturation()).isNull();
        assertThat(defaults.liming().source()).isEqualTo("Manual RS/SC, 2016, Tabela 5.1");
        assertThat(defaults.liming().note()).contains("mais sensível");
        assertThat(defaults.limingReason()).isNull();
    }

    /* Tabela 5.1: "pH 6,5 Alfafa, aspargo, macieira ..."; "pH 5,5 ... batata ...". */
    @Test
    void south_appleIsPh65_andPotatoIsPh55() {
        assertThat(resolver.resolve(SoilRegion.SOUTH, "Macieira").liming().targetPh()).isEqualTo(TargetPh.PH_6_5);
        assertThat(resolver.resolve(SoilRegion.SOUTH, "batata").liming().targetPh()).isEqualTo(TargetPh.PH_5_5);
    }

    /* Tabela 5.1: "Sem pH de referência ... erva-mate, eucalipto, pinus, mandioca". */
    @Test
    void south_cropWithoutReferencePh_isNotFilled_andSaysWhy() {
        CropDefaults defaults = resolver.resolve(SoilRegion.SOUTH, "Erva-mate");

        assertThat(defaults.liming()).isNull();
        assertThat(defaults.limingReason()).contains("não traz pH de referência").contains("Tabela 5.1");
    }

    /* O arroz irrigado muda de linha conforme o sistema: 5,5 em solo seco; sem referência no pré-germinado. */
    @Test
    void south_irrigatedRice_dependsOnTheSystem() {
        CropDefaults defaults = resolver.resolve(SoilRegion.SOUTH, "Arroz irrigado");

        assertThat(defaults.liming()).isNull();
        assertThat(defaults.limingReason()).contains("solo seco").contains("pré-germinado");
    }

    /* Algodão e café não constam na Tabela 5.1. */
    @Test
    void south_cropMissingFromTable51_isNotFilled() {
        assertThat(resolver.resolve(SoilRegion.SOUTH, "Algodão").limingReason()).contains("não consta na Tabela 5.1");
    }

    /* Boletim 100 (1996): soja 19.12 "a 60%"; feijão 19.5 "a 70%"; café 15.4 "da camada arável a 50%";
       cana 22.3 "a 60%"; citros 17.8 "a 70%"; algodão 16.3 "a 70%". */
    @Test
    void saoPaulo_baseSaturation_fromBoletim100() {
        assertThat(resolver.resolve(SoilRegion.SAO_PAULO, "Soja").liming().targetBaseSaturation()).isEqualTo(60);
        assertThat(resolver.resolve(SoilRegion.SAO_PAULO, "Feijão").liming().targetBaseSaturation()).isEqualTo(70);
        assertThat(resolver.resolve(SoilRegion.SAO_PAULO, "Café").liming().targetBaseSaturation()).isEqualTo(50);
        assertThat(resolver.resolve(SoilRegion.SAO_PAULO, "Cana-de-açúcar").liming().targetBaseSaturation())
                .isEqualTo(60);
        assertThat(resolver.resolve(SoilRegion.SAO_PAULO, "Laranja").liming().targetBaseSaturation()).isEqualTo(70);
        assertThat(resolver.resolve(SoilRegion.SAO_PAULO, "Algodão").liming().targetBaseSaturation()).isEqualTo(70);
        assertThat(resolver.resolve(SoilRegion.SAO_PAULO, "Soja").liming().source())
                .isEqualTo("Boletim 100, IAC, 2. ed., 1996");
    }

    /* 13.5: "70% para aveia branca e 50% para aveia preta e centeio". */
    @Test
    void saoPaulo_whiteAndBlackOat_areDifferentRows() {
        assertThat(resolver.resolve(SoilRegion.SAO_PAULO, "Aveia branca").liming().targetBaseSaturation())
                .isEqualTo(70);
        assertThat(resolver.resolve(SoilRegion.SAO_PAULO, "Aveia preta").liming().targetBaseSaturation())
                .isEqualTo(50);
    }

    /* 13.7: "a 70% ... Em solos com teores de matéria orgânica acima de 50 g/dm3, basta ... 50%". */
    @Test
    void saoPaulo_conditionalRow_isNotFilled_andShowsTheRule() {
        CropDefaults corn = resolver.resolve(SoilRegion.SAO_PAULO, "Milho");
        CropDefaults wheat = resolver.resolve(SoilRegion.SAO_PAULO, "Trigo");

        assertThat(corn.liming()).isNull();
        assertThat(corn.limingReason()).contains("70%").contains("50 g/dm³");
        assertThat(wheat.limingReason()).contains("IAC-24");
    }

    /* Circular Técnica 33: V 50% é o que o texto afirma para a soja; as outras culturas não são nomeadas. */
    @Test
    void cerrado_onlySoybeanIsFilled() {
        CropDefaults soybean = resolver.resolve(SoilRegion.CERRADO, "Soja");
        CropDefaults corn = resolver.resolve(SoilRegion.CERRADO, "Milho");

        assertThat(soybean.liming().targetBaseSaturation()).isEqualTo(50);
        assertThat(soybean.liming().source()).isEqualTo("Circular Técnica 33, Embrapa Cerrados, 1996");
        assertThat(corn.liming()).isNull();
        assertThat(corn.limingReason()).contains("só para a soja");
    }

    /* Quadro 8.1 (5ª Aproximação): café, mt 25, X 3,5, Ve 60. */
    @Test
    void minasGerais_usesQuadro81_forBothMethods() {
        CropDefaults defaults = resolver.resolve(SoilRegion.MINAS_GERAIS, "Café");

        assertThat(defaults.liming().limingCrop()).isEqualTo(LimingCrop.COFFEE);
        assertThat(defaults.liming().targetBaseSaturation()).isEqualTo(60);
        assertThat(defaults.liming().source()).isEqualTo("5ª Aproximação, CFSEMG, 1999, Quadro 8.1");
        assertThat(resolver.resolve(SoilRegion.MINAS_GERAIS, "Soja").liming().limingCrop())
                .isEqualTo(LimingCrop.BEAN_SOYBEAN_GREEN_MANURE);
    }

    @Test
    void minasGerais_cropMissingFromQuadro81_isNotFilled() {
        assertThat(resolver.resolve(SoilRegion.MINAS_GERAIS, "Cevada").limingReason())
                .contains("não consta no Quadro 8.1");
    }

    @Test
    void undefinedRegion_fillsNoLimingTarget() {
        CropDefaults defaults = resolver.resolve(SoilRegion.UNDEFINED, "Soja");

        assertThat(defaults.liming()).isNull();
        assertThat(defaults.limingReason()).contains("região");
    }

    /* Circular Técnica 32: 50 x argila para anuais, 75 x argila para perenes. */
    @Test
    void gypsum_cycleAndBoletim100Crop_followTheCrop() {
        CropDefaults soybean = resolver.resolve(SoilRegion.CERRADO, "Soja");
        CropDefaults coffee = resolver.resolve(SoilRegion.SAO_PAULO, "Café");

        assertThat(soybean.gypsum().cropCycleType()).isEqualTo(CropCycleType.ANNUAL);
        assertThat(soybean.gypsum().boletim100Crop()).isEqualTo(Boletim100GypsumCrop.GENERAL);
        assertThat(coffee.gypsum().cropCycleType()).isEqualTo(CropCycleType.PERENNIAL);
        assertThat(coffee.gypsum().boletim100Crop()).isEqualTo(Boletim100GypsumCrop.COFFEE);
    }

    /* Cana é semiperene: a CT 32 só separa anuais e perenes, então o ciclo não é preenchido. */
    @Test
    void gypsum_sugarcane_hasNoCycleButHasItsBoletim100Row() {
        CropDefaults sugarcane = resolver.resolve(SoilRegion.SAO_PAULO, "cana");

        assertThat(sugarcane.gypsum().cropCycleType()).isNull();
        assertThat(sugarcane.gypsum().cycleReason()).contains("semiperene");
        assertThat(sugarcane.gypsum().boletim100Crop()).isEqualTo(Boletim100GypsumCrop.SUGARCANE);
    }

    @Test
    void unknownCrop_fillsNothing_andSaysWhy() {
        CropDefaults defaults = resolver.resolve(SoilRegion.SOUTH, "Quinoa");

        assertThat(defaults.crop()).isNull();
        assertThat(defaults.liming()).isNull();
        assertThat(defaults.gypsum()).isNull();
        assertThat(defaults.limingReason()).contains("Quinoa").contains("não está na tabela");
    }

    @Test
    void blankCrop_fillsNothing() {
        CropDefaults defaults = resolver.resolve(SoilRegion.SOUTH, "  ");

        assertThat(defaults.crop()).isNull();
        assertThat(defaults.limingReason()).contains("não tem cultura");
    }

    /* O cadastro é texto livre: acento, caixa, hífen e espaços não mudam a cultura. */
    @Test
    void matching_ignoresAccentsCaseHyphensAndSpaces() {
        assertThat(FieldCrop.match(" SOJA ")).contains(FieldCrop.SOYBEAN);
        assertThat(FieldCrop.match("cana de acucar")).contains(FieldCrop.SUGARCANE);
        assertThat(FieldCrop.match("Arroz  de   sequeiro")).contains(FieldCrop.UPLAND_RICE);
        assertThat(FieldCrop.match("aveia")).isEmpty();
    }
}
