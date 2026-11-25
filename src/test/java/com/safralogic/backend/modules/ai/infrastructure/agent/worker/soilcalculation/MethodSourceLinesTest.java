package com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;

class MethodSourceLinesTest {

    @Test
    void everyLimingAndGypsumMethodOfARegion_hasLabeledLines() {
        List<AgronomicMethod> methods = new ArrayList<>();
        for (SoilRegion region : SoilRegion.values()) {
            methods.addAll(region.getAcceptedLimingMethods());
            if (region.getGypsumMethod() != null) {
                methods.add(region.getGypsumMethod());
            }
        }

        assertThat(methods).isNotEmpty().allSatisfy(method ->
                assertThat(MethodSourceLines.of(method)).as(method.name()).isNotEmpty());
    }
}
