package com.safralogic.backend.modules.alert.application;

import static com.safralogic.backend.modules.alert.AlertFixture.TODAY;
import static com.safralogic.backend.modules.alert.AlertFixture.operation;
import static com.safralogic.backend.modules.alert.AlertFixture.soilReport;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.safralogic.backend.modules.alert.application.service.AlertSettings;
import com.safralogic.backend.modules.alert.application.service.GenerateAlertsService;
import com.safralogic.backend.modules.alert.application.service.ReconcileAlertsService;
import com.safralogic.backend.modules.alert.domain.entity.Alert;
import com.safralogic.backend.modules.alert.domain.enums.AlertSeverity;
import com.safralogic.backend.modules.alert.domain.enums.AlertType;
import com.safralogic.backend.modules.alert.domain.model.WeatherCheck;
import com.safralogic.backend.modules.alert.domain.model.WeatherFinding;
import com.safralogic.backend.modules.alert.domain.port.AlertSavePort;
import com.safralogic.backend.modules.alert.domain.port.LatestSoilReportsPort;
import com.safralogic.backend.modules.alert.domain.port.OperationWeatherPort;
import com.safralogic.backend.modules.alert.domain.port.PendingOperationsPort;
import com.safralogic.backend.modules.alert.domain.service.SoilReportExpiryPolicy;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;

class GenerateAlertsServiceTest {

    private final PendingOperationsPort operations = mock(PendingOperationsPort.class);
    private final LatestSoilReportsPort soilReports = mock(LatestSoilReportsPort.class);
    private final OperationWeatherPort weather = mock(OperationWeatherPort.class);
    private final AlertSavePort save = mock(AlertSavePort.class);
    private final ReconcileAlertsService reconcile = mock(ReconcileAlertsService.class);
    private GenerateAlertsService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(TODAY.atTime(6, 0).atZone(ZoneId.of("America/Sao_Paulo")).toInstant(),
                ZoneId.of("America/Sao_Paulo"));
        service = new GenerateAlertsService(operations, soilReports, weather, save, reconcile,
                new SoilReportExpiryPolicy(24), new AlertSettings(7, 60), clock);
        when(save.saveIfAbsent(any())).thenReturn(true);
        when(soilReports.findLatestReports()).thenReturn(List.of());
    }

    private List<Alert> saved() {
        ArgumentCaptor<Alert> captor = ArgumentCaptor.forClass(Alert.class);
        verify(save, org.mockito.Mockito.atLeast(0)).saveIfAbsent(captor.capture());
        return captor.getAllValues();
    }

    @Test
    void execute_asksOperationsFromLookbackToHorizon() {
        when(operations.findPendingBetween(any(), any())).thenReturn(List.of());

        service.execute();

        verify(operations).findPendingBetween(TODAY.minusDays(60), TODAY.plusDays(7));
    }

    @Test
    void execute_pastPendingOperation_createsOverdueAlert_withoutLookingAtWeather() {
        when(operations.findPendingBetween(any(), any()))
                .thenReturn(List.of(operation(1, OperationType.SPRAYING, TODAY.minusDays(2))));

        var summary = service.execute();

        assertThat(saved()).singleElement().satisfies(a -> assertThat(a.getType()).isEqualTo(AlertType.OVERDUE_OPERATION));
        assertThat(summary.created()).isEqualTo(1);
        verify(weather, never()).check(any());
    }

    @Test
    void execute_upcomingOperationWithRisk_createsWeatherAlert() {
        var op = operation(2, OperationType.SPRAYING, TODAY.plusDays(2));
        when(operations.findPendingBetween(any(), any())).thenReturn(List.of(op));
        when(weather.check(op)).thenReturn(WeatherCheck.risk(new WeatherFinding(AlertSeverity.HIGH, "Vento de 14 km/h inadequado (deriva).")));

        service.execute();

        assertThat(saved()).singleElement().satisfies(a -> {
            assertThat(a.getType()).isEqualTo(AlertType.WEATHER_RISK);
            assertThat(a.getSeverity()).isEqualTo(AlertSeverity.HIGH);
        });
    }

    @Test
    void execute_clearOrNotAssessedWeather_createsNothing() {
        var clear = operation(3, OperationType.PLANTING, TODAY.plusDays(1));
        var noRule = operation(4, OperationType.FERTILIZING, TODAY.plusDays(1));
        when(operations.findPendingBetween(any(), any())).thenReturn(List.of(clear, noRule));
        when(weather.check(clear)).thenReturn(WeatherCheck.clear());
        when(weather.check(noRule)).thenReturn(WeatherCheck.notAssessed());

        var summary = service.execute();

        verify(save, never()).saveIfAbsent(any());
        assertThat(summary.created()).isZero();
    }

    @Test
    void execute_todayOperation_isNotOverdue_andGetsWeatherCheck() {
        var op = operation(5, OperationType.HARVESTING, TODAY);
        when(operations.findPendingBetween(any(), any())).thenReturn(List.of(op));
        when(weather.check(op)).thenReturn(WeatherCheck.clear());

        service.execute();

        verify(weather).check(op);
        verify(save, never()).saveIfAbsent(any());
    }

    @Test
    void execute_weatherProviderThrows_otherOperationsStillProcessed() {
        var broken = operation(6, OperationType.SPRAYING, TODAY.plusDays(1));
        var late = operation(7, OperationType.PLANTING, TODAY.minusDays(3));
        when(operations.findPendingBetween(any(), any())).thenReturn(List.of(broken, late));
        when(weather.check(broken)).thenThrow(new IllegalStateException("provedor fora"));

        var summary = service.execute();

        assertThat(summary.created()).isEqualTo(1);
        assertThat(saved()).singleElement().satisfies(a -> assertThat(a.getOperationId()).isEqualTo(7L));
    }

    @Test
    void execute_expiredSoilReport_createsAlert_freshOneDoesNot() {
        when(operations.findPendingBetween(any(), any())).thenReturn(List.of());
        when(soilReports.findLatestReports()).thenReturn(List.of(
                soilReport(10, LocalDate.of(2024, 11, 16)),   // exatamente 24 meses: vence hoje
                soilReport(11, LocalDate.of(2024, 11, 17)))); // falta 1 dia

        service.execute();

        assertThat(saved()).singleElement().satisfies(a -> {
            assertThat(a.getType()).isEqualTo(AlertType.SOIL_REPORT_EXPIRED);
            assertThat(a.getFieldId()).isEqualTo(10L);
        });
    }

    @Test
    void execute_runningTwice_secondRunCreatesNothingNew() {
        when(operations.findPendingBetween(any(), any()))
                .thenReturn(List.of(operation(1, OperationType.SPRAYING, TODAY.minusDays(2))));
        when(save.saveIfAbsent(any())).thenReturn(true, false);

        var first = service.execute();
        var second = service.execute();

        assertThat(first.created()).isEqualTo(1);
        assertThat(second.created()).isZero();
        assertThat(second.alreadyExisting()).isEqualTo(1);
    }

    @Test
    void execute_saveFails_isCountedAndOthersContinue() {
        when(operations.findPendingBetween(any(), any())).thenReturn(List.of(
                operation(1, OperationType.SPRAYING, TODAY.minusDays(2)),
                operation(2, OperationType.SPRAYING, TODAY.minusDays(3))));
        when(save.saveIfAbsent(any())).thenThrow(new IllegalStateException("banco")).thenReturn(true);

        var summary = service.execute();

        assertThat(summary.failed()).isEqualTo(1);
        assertThat(summary.created()).isEqualTo(1);
    }

    @Test
    void execute_always_reconcilesAtTheEnd() {
        when(operations.findPendingBetween(any(), any())).thenReturn(List.of());
        when(reconcile.reconcileDaily()).thenReturn(3);

        assertThat(service.execute().resolved()).isEqualTo(3);
    }
}
