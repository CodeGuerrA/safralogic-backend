package com.safralogic.backend.modules.agrocalculator.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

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
}
