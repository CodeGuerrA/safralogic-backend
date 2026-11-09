package com.safralogic.backend.modules.cycle.domain.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;

class CycleTest {

    @Test
    void should_markAsCompletedWithEndDate_when_complete() {
        Cycle cycle = Cycle.builder().id(1L).status(CycleStatus.ACTIVE).build();

        cycle.complete(LocalDate.of(2026, 11, 9));

        assertThat(cycle.getStatus()).isEqualTo(CycleStatus.COMPLETED);
        assertThat(cycle.getEndDate()).isEqualTo(LocalDate.of(2026, 11, 9));
    }
}
