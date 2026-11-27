package com.safralogic.backend.modules.zarc.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.MonthDay;

import org.junit.jupiter.api.Test;

class DecendioDaysTest {

    @Test
    void firstAndLastDay_followTheConvention() {
        assertThat(Decendio.firstDay(1)).isEqualTo(MonthDay.of(1, 1));
        assertThat(Decendio.lastDay(1)).isEqualTo(MonthDay.of(1, 10));
        assertThat(Decendio.firstDay(2)).isEqualTo(MonthDay.of(1, 11));
        assertThat(Decendio.lastDay(2)).isEqualTo(MonthDay.of(1, 20));
        assertThat(Decendio.firstDay(3)).isEqualTo(MonthDay.of(1, 21));
        assertThat(Decendio.lastDay(3)).isEqualTo(MonthDay.of(1, 31));
        assertThat(Decendio.lastDay(36)).isEqualTo(MonthDay.of(12, 31));
    }

    @Test
    void lastDayOfTheThirdDecendioOfFebruary_is28_andNeverAnInvalidDate() {
        assertThat(Decendio.lastDay(6)).isEqualTo(MonthDay.of(2, 28));
    }

    @Test
    void firstAndLastDay_agreeWithOf() {
        for (int decendio = 1; decendio <= Decendio.COUNT; decendio++) {
            int year = 2027;
            assertThat(Decendio.of(Decendio.firstDay(decendio).atYear(year))).isEqualTo(decendio);
            assertThat(Decendio.of(Decendio.lastDay(decendio).atYear(year))).isEqualTo(decendio);
        }
    }
}
