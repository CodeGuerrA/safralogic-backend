package com.safralogic.backend.modules.ndvi.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.ndvi.application.service.ObservationPeriodResolver.Periods;

class ObservationPeriodResolverTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 16);
    private final ObservationPeriodResolver resolver = new ObservationPeriodResolver();

    private static Cycle cycle(String name, String start, String end) {
        return Cycle.builder().name(name).startDate(LocalDate.parse(start))
                .endDate(end == null ? null : LocalDate.parse(end)).build();
    }

    @Test
    void newestCycleIsCurrentAndTheOneBeforeIsPrevious() {
        Periods periods = resolver.fromCycles(List.of(
                cycle("Soja 2024/25", "2024-10-01", "2025-03-01"),
                cycle("Soja 2025/26", "2025-10-01", null)), TODAY, 366);

        assertThat(periods.current().label()).isEqualTo("Soja 2025/26");
        assertThat(periods.current().end()).isEqualTo(TODAY);
        assertThat(periods.previous().label()).isEqualTo("Soja 2024/25");
        assertThat(periods.previous().end()).isEqualTo(LocalDate.of(2025, 3, 1));
    }

    @Test
    void singleCycle_hasNoPrevious() {
        Periods periods = resolver.fromCycles(List.of(cycle("Soja", "2026-10-01", null)), TODAY, 366);

        assertThat(periods.previous()).isNull();
    }

    @Test
    void fieldWithoutCycle_getsTheLastFiveMonthsAndTheSameStretchOneYearBefore() {
        Periods periods = resolver.fromCycles(List.of(), TODAY, 366);

        assertThat(periods.current().start()).isEqualTo(TODAY.minusDays(150));
        assertThat(periods.previous().end()).isEqualTo(TODAY.minusYears(1));
    }

    @Test
    void periodNeverGoesPastTodayNorBeyondTheMaximum() {
        Periods periods = resolver.fromRange(LocalDate.of(2026, 1, 1), LocalDate.of(2027, 3, 1), TODAY, 200);

        assertThat(periods.current().end()).isEqualTo(TODAY);
        assertThat(periods.current().start()).isEqualTo(TODAY.minusDays(200));
    }

    @Test
    void openCycleBeatsAnEndedOneEvenWithAnEarlierStart() {
        Cycle ended = Cycle.builder().id(9L).name("Milho").startDate(LocalDate.parse("2026-02-01"))
                .status(com.safralogic.backend.modules.cycle.domain.enums.CycleStatus.COMPLETED).build();
        Cycle open = Cycle.builder().id(1L).name("Soja").startDate(LocalDate.parse("2026-01-10")).build();

        Periods periods = resolver.fromCycles(List.of(ended, open), TODAY, 366);

        assertThat(periods.current().label()).isEqualTo("Soja");
        assertThat(periods.previous().label()).isEqualTo("Milho");
    }

    @Test
    void sameStart_highestIdWins() {
        Cycle first = Cycle.builder().id(3L).name("Primeira").startDate(LocalDate.parse("2026-01-10")).build();
        Cycle second = Cycle.builder().id(8L).name("Segunda").startDate(LocalDate.parse("2026-01-10")).build();

        Periods periods = resolver.fromCycles(List.of(first, second), TODAY, 366);

        assertThat(periods.current().label()).isEqualTo("Segunda");
    }

    @Test
    void whereThePeriodIsNotARealCycle_theLabelsAreNeutral() {
        Periods periods = resolver.fromRange(LocalDate.of(2026, 5, 1), LocalDate.of(2026, 8, 1), TODAY, 366);

        assertThat(periods.current().label()).isEqualTo("Período atual");
        assertThat(periods.previous().label()).isEqualTo("Período anterior");
    }
}
