package com.safralogic.backend.modules.alert.domain;

import static com.safralogic.backend.modules.alert.AlertFixture.TODAY;
import static com.safralogic.backend.modules.alert.AlertFixture.operation;
import static com.safralogic.backend.modules.alert.AlertFixture.soilReport;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.alert.domain.entity.Alert;
import com.safralogic.backend.modules.alert.domain.enums.AlertSeverity;
import com.safralogic.backend.modules.alert.domain.enums.AlertType;
import com.safralogic.backend.modules.alert.domain.model.WeatherFinding;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;

class AlertTest {

    @Test
    void overdueOperation_oneDayLate_isMediumAndSaysTheDay() {
        Alert alert = Alert.overdueOperation(operation(7, OperationType.SPRAYING, TODAY.minusDays(1)), TODAY);

        assertThat(alert.getType()).isEqualTo(AlertType.OVERDUE_OPERATION);
        assertThat(alert.getSeverity()).isEqualTo(AlertSeverity.MEDIUM);
        assertThat(alert.getMessage()).contains("pulverização", "Talhão Norte", "15/11/2026", "1 dia de atraso");
        assertThat(alert.getDedupeKey()).isEqualTo("OVERDUE_OPERATION:7");
        assertThat(alert.getUserId()).isEqualTo("ana");
        assertThat(alert.getOperationId()).isEqualTo(7L);
    }

    @Test
    void overdueOperation_aWeekLate_isHigh_andKeyDoesNotChangeFromOneDayToTheNext() {
        var op = operation(7, OperationType.PLANTING, TODAY.minusDays(8));

        Alert today = Alert.overdueOperation(op, TODAY);
        Alert tomorrow = Alert.overdueOperation(op, TODAY.plusDays(1));

        assertThat(today.getSeverity()).isEqualTo(AlertSeverity.HIGH);
        // mesma chave: atraso que cresce não vira alerta novo a cada dia
        assertThat(tomorrow.getDedupeKey()).isEqualTo(today.getDedupeKey());
    }

    @Test
    void weatherRisk_keyIncludesTheOperationDate_soReschedulingIsANewFact() {
        var finding = new WeatherFinding(AlertSeverity.HIGH, "Chuva prevista de 12,0 mm.");

        Alert a = Alert.weatherRisk(operation(7, OperationType.SPRAYING, TODAY.plusDays(2)), finding);
        Alert b = Alert.weatherRisk(operation(7, OperationType.SPRAYING, TODAY.plusDays(3)), finding);

        assertThat(a.getDedupeKey()).isEqualTo("WEATHER_RISK:7:2026-11-18");
        assertThat(b.getDedupeKey()).isNotEqualTo(a.getDedupeKey());
        assertThat(a.getSeverity()).isEqualTo(AlertSeverity.HIGH);
        assertThat(a.getMessage()).contains("18/11/2026", "Chuva prevista de 12,0 mm.");
    }

    @Test
    void soilReportExpired_hasNoOperation_andKeyFollowsTheReportDate() {
        Alert alert = Alert.soilReportExpired(soilReport(10, LocalDate.of(2024, 3, 10)), 24);

        assertThat(alert.getType()).isEqualTo(AlertType.SOIL_REPORT_EXPIRED);
        assertThat(alert.getOperationId()).isNull();
        assertThat(alert.getReferenceDate()).isEqualTo(LocalDate.of(2024, 3, 10));
        assertThat(alert.getDedupeKey()).isEqualTo("SOIL_REPORT_EXPIRED:10:2024-03-10");
        assertThat(alert.getMessage()).contains("10/03/2024", "24 meses");
    }

    @Test
    void markRead_isIdempotent_keepsTheFirstReadTime() {
        Alert alert = Alert.soilReportExpired(soilReport(10, LocalDate.of(2024, 3, 10)), 24);
        LocalDateTime first = LocalDateTime.of(2026, 11, 16, 8, 0);

        alert.markRead(first);
        alert.markRead(first.plusHours(5));

        assertThat(alert.isUnread()).isFalse();
        assertThat(alert.getReadAt()).isEqualTo(first);
    }

    @Test
    void resolve_isIdempotent_andClosesTheAlert() {
        Alert alert = Alert.soilReportExpired(soilReport(10, LocalDate.of(2024, 3, 10)), 24);
        LocalDateTime first = LocalDateTime.of(2026, 11, 16, 6, 0);

        assertThat(alert.isOpen()).isTrue();
        alert.resolve(first);
        alert.resolve(first.plusDays(1));

        assertThat(alert.isOpen()).isFalse();
        assertThat(alert.getResolvedAt()).isEqualTo(first);
    }
}
