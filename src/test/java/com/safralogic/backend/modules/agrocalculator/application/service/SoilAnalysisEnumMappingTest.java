package com.safralogic.backend.modules.agrocalculator.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.domain.enums.CationUnit;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.NutrientExtractor;
import com.safralogic.backend.modules.soilanalysis.domain.enums.OrganicMatterUnit;

/** A tradução explícita devolve, constante a constante, o mesmo que o antigo valueOf(name()) devolvia. */
class SoilAnalysisEnumMappingTest {

    @Test
    void everyOrganicMatterUnit_mapsToTheConstantOfTheSameName() {
        for (OrganicMatterUnit unit : OrganicMatterUnit.values()) {
            assertThat(SoilAnalysisEnumMapping.organicMatterUnit(unit).name()).isEqualTo(unit.name());
        }
    }

    @Test
    void everyExtractor_mapsToTheConstantOfTheSameName() {
        for (NutrientExtractor extractor : NutrientExtractor.values()) {
            assertThat(SoilAnalysisEnumMapping.extractor(extractor).name()).isEqualTo(extractor.name());
        }
    }

    @Test
    void missingValue_staysMissing() {
        assertThat(SoilAnalysisEnumMapping.organicMatterUnit(null)).isNull();
        assertThat(SoilAnalysisEnumMapping.extractor(null)).isNull();
    }

    private static SoilAnalysisLayer.SoilAnalysisLayerBuilder fullLayer() {
        return SoilAnalysisLayer.builder().calcium(new BigDecimal("1.95")).magnesium(new BigDecimal("0.74"))
                .potassium(new BigDecimal("0.24")).potentialAcidity(new BigDecimal("5.8"));
    }

    @Test
    void cmolcSample_withTheFourRequiredContents_isBuiltInCmolc() {
        var sample = SoilAnalysisEnumMapping.cmolcSample(fullLayer().build()).orElseThrow();

        assertThat(sample.unit()).isEqualTo(CationUnit.CMOLC_DM3);
        assertThat(sample.totalCec()).isEqualByComparingTo("8.73");
    }

    @Test
    void cmolcSample_missingAnyRequiredContent_isEmpty() {
        assertThat(SoilAnalysisEnumMapping.cmolcSample(fullLayer().calcium(null).build())).isEmpty();
        assertThat(SoilAnalysisEnumMapping.cmolcSample(fullLayer().magnesium(null).build())).isEmpty();
        assertThat(SoilAnalysisEnumMapping.cmolcSample(fullLayer().potassium(null).build())).isEmpty();
        assertThat(SoilAnalysisEnumMapping.cmolcSample(fullLayer().potentialAcidity(null).build())).isEmpty();
    }

    @Test
    void isDepth_matchesOnlyTheExactRange_andToleratesMissingDepth() {
        SoilAnalysisLayer surface = SoilAnalysisLayer.builder().depthFromCm(0).depthToCm(20).build();

        assertThat(surface.isDepth(0, 20)).isTrue();
        assertThat(surface.isDepth(20, 40)).isFalse();
        assertThat(SoilAnalysisLayer.builder().build().isDepth(0, 20)).isFalse();
    }
}
