package com.safralogic.backend.modules.zarc.domain.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.MonthDay;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.zarc.domain.enums.PlantingWindowStatus;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow.CropWindows;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow.CycleWindow;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow.SoilSource;
import com.safralogic.backend.modules.zarc.domain.model.PlantingManagement;
import com.safralogic.backend.modules.zarc.domain.model.RiskLevel;
import com.safralogic.backend.modules.zarc.domain.model.SoilGroup;
import com.safralogic.backend.modules.zarc.domain.model.ZarcCrop;
import com.safralogic.backend.modules.zarc.domain.model.ZarcMunicipality;

class PlantingWindowSummaryTest {

    private static List<RiskLevel> risks(int... decendiosWithRisk) {
        List<RiskLevel> risks = new ArrayList<>(Collections.nCopies(36, RiskLevel.NONE));
        for (int i = 0; i < decendiosWithRisk.length; i += 2) {
            risks.set(decendiosWithRisk[i] - 1, RiskLevel.fromPercent(decendiosWithRisk[i + 1]));
        }
        return risks;
    }

    private static FieldPlantingWindow window(List<RiskLevel> cycleRisks) {
        CropWindows soy = new CropWindows(ZarcCrop.SOYBEAN, "2026/2027", "Portaria 123", SoilGroup.AD3, 1, List.of(1, 2),
                true, List.of(new CycleWindow(21, "Grupo II", cycleRisks)));
        return new FieldPlantingWindow(PlantingWindowStatus.AVAILABLE, "Soja",
                new ZarcMunicipality(3550308L, "Rio Verde", "GO"), SoilSource.LAB_REPORT, List.of(soy),
                List.of(SoilGroup.AD3), PlantingManagement.SEQUEIRO, List.of(PlantingManagement.SEQUEIRO), null);
    }

    @Test
    void of_groupsConsecutiveDecendiosOfTheSameRisk_intoPeriodsWithDates() {
        // dec27 e dec28 com 20% (21/09 a 10/10), dec29 com 30% (11/10 a 20/10), dec33 com 20% (21/11 a 30/11).
        PlantingWindowSummary summary = PlantingWindowSummary.of(window(risks(27, 20, 28, 20, 29, 30, 33, 20)));

        assertThat(summary.status()).isEqualTo(PlantingWindowStatus.AVAILABLE);
        assertThat(summary.municipality()).isEqualTo("Rio Verde/GO");
        assertThat(summary.management()).isEqualTo("SEQUEIRO");
        PlantingWindowSummary.Crop crop = summary.crops().get(0);
        assertThat(crop.name()).isEqualTo("Soja");
        assertThat(crop.season()).isEqualTo("2026/2027");
        assertThat(crop.soilLabel()).isEqualTo("AD3");
        assertThat(crop.managementLevel()).isEqualTo(1);
        assertThat(crop.managementLevelAssumed()).isTrue();
        assertThat(crop.cycles().get(0).periods()).containsExactly(
                new PlantingWindowSummary.Period(MonthDay.of(9, 21), MonthDay.of(10, 10), 20),
                new PlantingWindowSummary.Period(MonthDay.of(10, 11), MonthDay.of(10, 20), 30),
                new PlantingWindowSummary.Period(MonthDay.of(11, 21), MonthDay.of(11, 30), 20));
    }

    @Test
    void of_aCycleWithNoIndicationAtAll_hasNoPeriods() {
        PlantingWindowSummary summary = PlantingWindowSummary.of(window(risks()));

        assertThat(summary.crops().get(0).cycles().get(0).periods()).isEmpty();
    }

    @Test
    void of_aWindowWithoutData_carriesOnlyTheReason() {
        FieldPlantingWindow without = FieldPlantingWindow.without(PlantingWindowStatus.CROP_NOT_SET, null, null,
                List.of());

        PlantingWindowSummary summary = PlantingWindowSummary.of(without);

        assertThat(summary.status()).isEqualTo(PlantingWindowStatus.CROP_NOT_SET);
        assertThat(summary.crops()).isEmpty();
        assertThat(summary.municipality()).isNull();
    }
}
