package com.safralogic.backend.modules.alert.application;

import static com.safralogic.backend.modules.alert.AlertFixture.TODAY;
import static com.safralogic.backend.modules.alert.AlertFixture.operation;
import static com.safralogic.backend.modules.alert.AlertFixture.planting;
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

import com.safralogic.backend.modules.alert.application.service.AlertCandidateSource;
import com.safralogic.backend.modules.alert.application.service.AlertSettings;
import com.safralogic.backend.modules.alert.application.service.GenerateAlertsService;
import com.safralogic.backend.modules.alert.application.service.OperationAlertCandidateSource;
import com.safralogic.backend.modules.alert.application.service.SoilReportAlertCandidateSource;
import com.safralogic.backend.modules.alert.application.service.ReconcileAlertsService;
import com.safralogic.backend.modules.alert.domain.entity.Alert;
import com.safralogic.backend.modules.alert.domain.enums.AlertSeverity;
import com.safralogic.backend.modules.alert.domain.enums.AlertType;
import com.safralogic.backend.modules.alert.domain.model.WeatherCheck;
import com.safralogic.backend.modules.alert.domain.model.WeatherFinding;
import com.safralogic.backend.modules.alert.domain.port.AlertSavePort;
import com.safralogic.backend.modules.alert.domain.port.LatestSoilReportsPort;
import com.safralogic.backend.modules.alert.domain.port.OperationWeatherPort;
import com.safralogic.backend.modules.alert.domain.port.PendingOperationsInWindowReader;
import com.safralogic.backend.modules.alert.domain.service.SoilReportExpiryPolicy;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;

class GenerateAlertsServiceTest {

    private final PendingOperationsInWindowReader operations = mock(PendingOperationsInWindowReader.class);
    private final LatestSoilReportsPort soilReports = mock(LatestSoilReportsPort.class);
    private final OperationWeatherPort weather = mock(OperationWeatherPort.class);
    private final AlertSavePort save = mock(AlertSavePort.class);
    private final ReconcileAlertsService reconcile = mock(ReconcileAlertsService.class);
    private GenerateAlertsService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(TODAY.atTime(6, 0).atZone(ZoneId.of("America/Sao_Paulo")).toInstant(),
                ZoneId.of("America/Sao_Paulo"));
        service = new GenerateAlertsService(List.of(
                new OperationAlertCandidateSource(operations, weather, new AlertSettings(7, 60)),
                new SoilReportAlertCandidateSource(soilReports, new SoilReportExpiryPolicy(24))),
                save, reconcile, clock);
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
    void execute_twoOwners_eachGetsTheirOwnAlerts_andNothingCrossesOver() {
        var ana = operation(1, OperationType.SPRAYING, TODAY.minusDays(2));
        var bruno = new com.safralogic.backend.modules.alert.domain.model.OperationRef(
                2L, "bruno", 20L, "Talhão Sul", 6L, "Fazenda Dois", OperationType.PLANTING.name(), OperationType.PLANTING.getDescription(),
                TODAY.minusDays(4), false);
        when(operations.findPendingBetween(any(), any())).thenReturn(List.of(ana, bruno));

        service.execute();

        assertThat(saved()).extracting(Alert::getUserId, Alert::getOperationId, Alert::getFieldName)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("ana", 1L, "Talhão Norte"),
                        org.assertj.core.groups.Tuple.tuple("bruno", 2L, "Talhão Sul"));
    }

    @Test
    void execute_rescheduledToTheFutureAndLateAgain_warnsAgain() {
        // 1ª rodada: atrasada desde dia 10. A rodada seguinte (outra data) é outro fato, com outra chave.
        var firstLateness = operation(1, OperationType.SPRAYING, TODAY.minusDays(6));
        var secondLateness = operation(1, OperationType.SPRAYING, TODAY.minusDays(1));
        when(operations.findPendingBetween(any(), any())).thenReturn(List.of(firstLateness), List.of(secondLateness));

        service.execute();
        service.execute();

        assertThat(saved()).extracting(Alert::getDedupeKey)
                .containsExactly("OVERDUE_OPERATION:1:2026-11-10", "OVERDUE_OPERATION:1:2026-11-15");
    }

    @Test
    void execute_operationsPhaseFails_soilReportsAndReconcileStillRun() {
        when(operations.findPendingBetween(any(), any())).thenThrow(new IllegalStateException("banco de operações fora"));
        when(soilReports.findLatestReports()).thenReturn(List.of(soilReport(10, LocalDate.of(2024, 3, 10))));
        when(reconcile.reconcileDaily()).thenReturn(2);

        var summary = service.execute();

        assertThat(summary.failed()).isEqualTo(1);
        assertThat(summary.created()).isEqualTo(1);
        assertThat(summary.resolved()).isEqualTo(2);
    }

    @Test
    void execute_soilPhaseFails_reconcileStillRuns() {
        when(operations.findPendingBetween(any(), any())).thenReturn(List.of());
        when(soilReports.findLatestReports()).thenThrow(new IllegalStateException("laudos fora"));
        when(reconcile.reconcileDaily()).thenReturn(4);

        var summary = service.execute();

        assertThat(summary.failed()).isEqualTo(1);
        assertThat(summary.resolved()).isEqualTo(4);
    }

    @Test
    void execute_reconcileFails_createdAlertsAreKept() {
        when(operations.findPendingBetween(any(), any()))
                .thenReturn(List.of(operation(1, OperationType.SPRAYING, TODAY.minusDays(2))));
        when(reconcile.reconcileDaily()).thenThrow(new IllegalStateException("reconciliação fora"));

        var summary = service.execute();

        assertThat(summary.created()).isEqualTo(1);
        assertThat(summary.failed()).isEqualTo(1);
        assertThat(summary.resolved()).isZero();
    }

    @Test
    void execute_always_reconcilesAtTheEnd() {
        when(operations.findPendingBetween(any(), any())).thenReturn(List.of());
        when(reconcile.reconcileDaily()).thenReturn(3);

        assertThat(service.execute().resolved()).isEqualTo(3);
    }

    // ---- generateForUser: o que é barato, na leitura (sem clima) ----

    @Test
    void forUser_overdueOperationOfTheUser_becomesAlert_askingOnlyThePastWindow() {
        when(operations.findPendingBetween(any(String.class), any(), any()))
                .thenReturn(List.of(operation(1, OperationType.SPRAYING, TODAY.minusDays(2))));

        var summary = service.generateForUser("ana");

        verify(operations).findPendingBetween("ana", TODAY.minusDays(60), TODAY.minusDays(1));
        assertThat(saved()).singleElement().satisfies(a -> {
            assertThat(a.getType()).isEqualTo(AlertType.OVERDUE_OPERATION);
            assertThat(a.getUserId()).isEqualTo("ana");
        });
        assertThat(summary.created()).isEqualTo(1);
    }

    @Test
    void forUser_neverAsksForTheOtherUsersOperations_norForTheWholeSystem() {
        when(operations.findPendingBetween(any(String.class), any(), any())).thenReturn(List.of());

        service.generateForUser("ana");

        verify(operations, never()).findPendingBetween(any(LocalDate.class), any(LocalDate.class));
        verify(soilReports, never()).findLatestReports();
        verify(operations, never()).findPendingBetween(org.mockito.ArgumentMatchers.eq("bruno"), any(), any());
    }

    @Test
    void forUser_operationOfTodayOrFuture_isNotOverdue_andWeatherIsNeverConsulted() {
        when(operations.findPendingBetween(any(String.class), any(), any())).thenReturn(List.of(
                operation(1, OperationType.SPRAYING, TODAY),
                operation(2, OperationType.SPRAYING, TODAY.plusDays(3))));

        var summary = service.generateForUser("ana");

        verify(save, never()).saveIfAbsent(any());
        verify(weather, never()).check(any());
        assertThat(summary.created()).isZero();
    }

    @Test
    void forUser_expiredSoilReport_becomesAlert_freshOneDoesNot() {
        when(operations.findPendingBetween(any(String.class), any(), any())).thenReturn(List.of());
        when(soilReports.findLatestReports("ana")).thenReturn(List.of(
                soilReport(10, LocalDate.of(2024, 11, 16)),
                soilReport(11, LocalDate.of(2024, 11, 17))));

        service.generateForUser("ana");

        assertThat(saved()).singleElement().satisfies(a -> {
            assertThat(a.getType()).isEqualTo(AlertType.SOIL_REPORT_EXPIRED);
            assertThat(a.getFieldId()).isEqualTo(10L);
        });
        verify(weather, never()).check(any());
    }

    @Test
    void forUser_sameRuleAsTheDailyRoutine_sameAlertKey() {
        var late = operation(1, OperationType.SPRAYING, TODAY.minusDays(2));
        when(operations.findPendingBetween(any(LocalDate.class), any(LocalDate.class))).thenReturn(List.of(late));
        when(operations.findPendingBetween(any(String.class), any(), any())).thenReturn(List.of(late));

        service.execute();
        service.generateForUser("ana");

        assertThat(saved()).extracting(Alert::getDedupeKey).containsOnly("OVERDUE_OPERATION:1:2026-11-14").hasSize(2);
    }

    @Test
    void forUser_runningTwiceInARow_secondTimeFindsItAlready_andDoesNotDuplicate() {
        when(operations.findPendingBetween(any(String.class), any(), any()))
                .thenReturn(List.of(operation(1, OperationType.SPRAYING, TODAY.minusDays(2))));
        when(save.saveIfAbsent(any())).thenReturn(true, false);

        var first = service.generateForUser("ana");
        var second = service.generateForUser("ana");

        assertThat(first.created()).isEqualTo(1);
        assertThat(second.created()).isZero();
        assertThat(second.alreadyExisting()).isEqualTo(1);
    }

    @Test
    void forUser_operationsFail_soilReportsStillRun_andNothingIsThrown() {
        when(operations.findPendingBetween(any(String.class), any(), any())).thenThrow(new IllegalStateException("fora"));
        when(soilReports.findLatestReports("ana")).thenReturn(List.of(soilReport(10, LocalDate.of(2024, 3, 10))));

        var summary = service.generateForUser("ana");

        assertThat(summary.failed()).isEqualTo(1);
        assertThat(summary.created()).isEqualTo(1);
    }

    @Test
    void execute_pendingPlantingOutOfZarcWindow_createsAttentionAlertKeyedByOperationAndDate() {
        when(operations.findPendingBetween(any(), any())).thenReturn(List.of(planting(7, TODAY.plusDays(20), true)));
        when(weather.check(any())).thenReturn(WeatherCheck.notAssessed());

        service.execute();

        assertThat(saved()).singleElement().satisfies(a -> {
            assertThat(a.getType()).isEqualTo(AlertType.ZARC_PLANTING_OUT_OF_WINDOW);
            assertThat(a.getSeverity()).isEqualTo(AlertSeverity.MEDIUM);
            assertThat(a.getOperationId()).isEqualTo(7L);
            assertThat(a.getReferenceDate()).isEqualTo(TODAY.plusDays(20));
            assertThat(a.getDedupeKey()).isEqualTo("ZARC_PLANTING_OUT_OF_WINDOW:7:" + TODAY.plusDays(20));
        });
    }

    @Test
    void execute_plantingInsideTheZarcWindow_createsNoZarcAlert() {
        when(operations.findPendingBetween(any(), any())).thenReturn(List.of(planting(8, TODAY.plusDays(20), false)));
        when(weather.check(any())).thenReturn(WeatherCheck.notAssessed());

        service.execute();

        assertThat(saved()).isEmpty();
    }

    @Test
    void execute_runningTwice_doesNotDuplicateTheZarcAlert() {
        when(operations.findPendingBetween(any(), any())).thenReturn(List.of(planting(7, TODAY.plusDays(20), true)));
        when(weather.check(any())).thenReturn(WeatherCheck.notAssessed());
        when(save.saveIfAbsent(any())).thenReturn(true, false);

        var first = service.execute();
        var second = service.execute();

        assertThat(first.created()).isEqualTo(1);
        assertThat(second.created()).isZero();
        assertThat(second.alreadyExisting()).isEqualTo(1);
        // mesma chave nas duas rodadas: é a chave que a persistência usa para não gravar duas vezes
        assertThat(saved()).extracting(Alert::getDedupeKey).containsOnly("ZARC_PLANTING_OUT_OF_WINDOW:7:" + TODAY.plusDays(20));
    }

    // ---- as fontes são estratégias: uma nova entra sem mexer no serviço, e uma que cai não derruba as outras ----

    @Test
    void execute_sourceThatThrows_isCountedAsFailedPhase_andTheNextSourceStillRuns() {
        AlertCandidateSource broken = mock(AlertCandidateSource.class);
        when(broken.phase()).thenReturn("broken");
        org.mockito.Mockito.doThrow(new IllegalStateException("fonte fora")).when(broken).forEachCandidate(any(), any());
        when(operations.findPendingBetween(any(), any()))
                .thenReturn(List.of(operation(1, OperationType.SPRAYING, TODAY.minusDays(2))));
        var custom = new GenerateAlertsService(
                List.of(broken, new OperationAlertCandidateSource(operations, weather, new AlertSettings(7, 60))),
                save, reconcile, Clock.fixed(TODAY.atTime(6, 0).atZone(ZoneId.of("America/Sao_Paulo")).toInstant(),
                        ZoneId.of("America/Sao_Paulo")));

        var summary = custom.execute();

        assertThat(summary.failed()).isEqualTo(1);
        assertThat(summary.created()).isEqualTo(1);
    }

    @Test
    void forUser_usesTheUserEntryOfEverySource_withoutTheSystemWideOne() {
        AlertCandidateSource extra = mock(AlertCandidateSource.class);
        when(extra.phase()).thenReturn("extra");
        var custom = new GenerateAlertsService(List.of(extra), save, reconcile,
                Clock.fixed(TODAY.atTime(6, 0).atZone(ZoneId.of("America/Sao_Paulo")).toInstant(),
                        ZoneId.of("America/Sao_Paulo")));

        custom.generateForUser("ana");

        verify(extra).forEachCandidateOf(org.mockito.ArgumentMatchers.eq("ana"), org.mockito.ArgumentMatchers.eq(TODAY), any());
        verify(extra, never()).forEachCandidate(any(), any());
    }
}
