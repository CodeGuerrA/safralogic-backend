package com.safralogic.backend.modules.alert.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.alert.domain.service.SoilReportExpiryPolicy;

class SoilReportExpiryPolicyTest {

    private final SoilReportExpiryPolicy policy = new SoilReportExpiryPolicy(24);

    @Test
    void isExpired_dayBeforeTheDeadline_false() {
        assertThat(policy.isExpired(LocalDate.of(2024, 3, 10), LocalDate.of(2026, 3, 9))).isFalse();
    }

    @Test
    void isExpired_onTheDeadlineDay_true() {
        assertThat(policy.isExpired(LocalDate.of(2024, 3, 10), LocalDate.of(2026, 3, 10))).isTrue();
    }

    @Test
    void isExpired_leapDayReport_usesLastDayOfFebruary() {
        // 29/02/2024 + 24 meses = 28/02/2026
        assertThat(policy.isExpired(LocalDate.of(2024, 2, 29), LocalDate.of(2026, 2, 27))).isFalse();
        assertThat(policy.isExpired(LocalDate.of(2024, 2, 29), LocalDate.of(2026, 2, 28))).isTrue();
    }

    @Test
    void constructor_zeroMonths_isRejected() {
        assertThatThrownBy(() -> new SoilReportExpiryPolicy(0)).isInstanceOf(IllegalArgumentException.class);
    }
}
