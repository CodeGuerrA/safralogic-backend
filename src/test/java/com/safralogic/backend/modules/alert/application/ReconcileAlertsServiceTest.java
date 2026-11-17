package com.safralogic.backend.modules.alert.application;

import static com.safralogic.backend.modules.alert.AlertFixture.TODAY;
import static com.safralogic.backend.modules.alert.AlertFixture.operation;
import static com.safralogic.backend.modules.alert.AlertFixture.planting;
import static com.safralogic.backend.modules.alert.AlertFixture.soilReport;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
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

import com.safralogic.backend.modules.alert.application.service.OperationStaleAlertDetector;
import com.safralogic.backend.modules.alert.application.service.ReconcileAlertsService;
import com.safralogic.backend.modules.alert.application.service.SoilReportStaleAlertDetector;
import com.safralogic.backend.modules.alert.domain.entity.Alert;
import com.safralogic.backend.modules.alert.domain.enums.AlertSeverity;
import com.safralogic.backend.modules.alert.domain.model.WeatherCheck;
import com.safralogic.backend.modules.alert.domain.model.WeatherFinding;
import com.safralogic.backend.modules.alert.domain.port.AlertResolver;
import com.safralogic.backend.modules.alert.domain.port.LatestSoilReportsPort;
import com.safralogic.backend.modules.alert.domain.port.OperationWeatherPort;
import com.safralogic.backend.modules.alert.domain.port.OpenAlertsReader;
import com.safralogic.backend.modules.alert.domain.port.PendingOperationsByIdReader;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;

class ReconcileAlertsServiceTest {

    private final OpenAlertsReader find = mock(OpenAlertsReader.class);
    private final AlertResolver update = mock(AlertResolver.class);
    private final PendingOperationsByIdReader pending = mock(PendingOperationsByIdReader.class);
    private final LatestSoilReportsPort soil = mock(LatestSoilReportsPort.class);
    private final OperationWeatherPort weather = mock(OperationWeatherPort.class);
    private ReconcileAlertsService service;

    @BeforeEach
    void setUp() {
        ZoneId zone = ZoneId.of("America/Sao_Paulo");
        service = new ReconcileAlertsService(find, update,
                List.of(new OperationStaleAlertDetector(pending, weather), new SoilReportStaleAlertDetector(soil)),
                Clock.fixed(TODAY.atTime(9, 0).atZone(zone).toInstant(), zone));
    }

    /** Uma página só e, depois dela, a página vazia que encerra a rotina (keyset por id). */
    private void openAlerts(Alert... alerts) {
        List<Alert> all = List.of(alerts);
        when(find.findOpenAfterId(eq(0L), anyInt())).thenReturn(all);
        when(find.findOpenAfterId(eq(all.get(all.size() - 1).getId()), anyInt())).thenReturn(List.of());
    }

    private Alert withId(Alert alert, long id) {
        return alert.toBuilder().id(id).build();
    }

    private List<Long> resolvedIds() {
        @SuppressWarnings("unchecked")
        ArgumentCaptor<java.util.Collection<Long>> captor = ArgumentCaptor.forClass(java.util.Collection.class);
        verify(update).resolveAll(captor.capture(), any());
        return List.copyOf(captor.getValue());
    }

    @Test
    void onRead_finalizedOperation_resolvesItsOverdueAlert() {
        var op = operation(1, OperationType.SPRAYING, TODAY.minusDays(3));
        Alert alert = withId(Alert.overdueOperation(op, TODAY), 100);
        when(find.findOpenByUserId("ana")).thenReturn(List.of(alert));
        when(pending.findPendingByIds(anyCollection())).thenReturn(List.of()); // não está mais pendente

        service.reconcileOnRead("ana");

        assertThat(resolvedIds()).containsExactly(100L);
    }

    @Test
    void onRead_stillPendingAndStillLate_keepsTheAlert() {
        var op = operation(1, OperationType.SPRAYING, TODAY.minusDays(3));
        when(find.findOpenByUserId("ana")).thenReturn(List.of(withId(Alert.overdueOperation(op, TODAY), 100)));
        when(pending.findPendingByIds(anyCollection())).thenReturn(List.of(op));

        service.reconcileOnRead("ana");

        verify(update, never()).resolveAll(any(), any());
    }

    @Test
    void onRead_overdueOperationRescheduledToTheFuture_resolves() {
        var late = operation(1, OperationType.SPRAYING, TODAY.minusDays(3));
        var rescheduled = operation(1, OperationType.SPRAYING, TODAY.plusDays(2));
        when(find.findOpenByUserId("ana")).thenReturn(List.of(withId(Alert.overdueOperation(late, TODAY), 100)));
        when(pending.findPendingByIds(anyCollection())).thenReturn(List.of(rescheduled));

        service.reconcileOnRead("ana");

        assertThat(resolvedIds()).containsExactly(100L);
    }

    @Test
    void onRead_overdueOperationMovedFromOnePastDateToAnother_resolvesTheOldOne() {
        var before = operation(1, OperationType.SPRAYING, TODAY.minusDays(5));
        var after = operation(1, OperationType.SPRAYING, TODAY.minusDays(2));
        when(find.findOpenByUserId("ana")).thenReturn(List.of(withId(Alert.overdueOperation(before, TODAY), 100)));
        when(pending.findPendingByIds(anyCollection())).thenReturn(List.of(after));

        service.reconcileOnRead("ana");

        // continua atrasada, mas o aviso era da data antiga: sai, e a rotina cria o da data nova
        assertThat(resolvedIds()).containsExactly(100L);
    }

    @Test
    void onRead_weatherAlertWhenOperationMovedToAnotherDay_resolves_withoutCallingForecast() {
        var original = operation(2, OperationType.SPRAYING, TODAY.plusDays(2));
        var moved = operation(2, OperationType.SPRAYING, TODAY.plusDays(4));
        var finding = new WeatherFinding(AlertSeverity.HIGH, "Chuva.");
        when(find.findOpenByUserId("ana")).thenReturn(List.of(withId(Alert.weatherRisk(original, finding), 200)));
        when(pending.findPendingByIds(anyCollection())).thenReturn(List.of(moved));

        service.reconcileOnRead("ana");

        assertThat(resolvedIds()).containsExactly(200L);
        verify(weather, never()).check(any());
    }

    @Test
    void onRead_noOperationAlerts_doesNotQueryOperations() {
        when(find.findOpenByUserId("ana")).thenReturn(List.of(
                withId(Alert.soilReportExpired(soilReport(10, LocalDate.of(2024, 3, 10)), 24), 300)));

        service.reconcileOnRead("ana");

        verify(pending, never()).findPendingByIds(any());
        verify(update, never()).resolveAll(any(), any());
    }

    @Test
    void daily_weatherNowClear_resolves_butNotAssessedKeeps() {
        var clearOp = operation(3, OperationType.PLANTING, TODAY.plusDays(1));
        var unknownOp = operation(4, OperationType.HARVESTING, TODAY.plusDays(1));
        var finding = new WeatherFinding(AlertSeverity.MEDIUM, "Chuva forte.");
        openAlerts(withId(Alert.weatherRisk(clearOp, finding), 1), withId(Alert.weatherRisk(unknownOp, finding), 2));
        when(pending.findPendingByIds(anyCollection())).thenReturn(List.of(clearOp, unknownOp));
        when(weather.check(clearOp)).thenReturn(WeatherCheck.clear());
        when(weather.check(unknownOp)).thenReturn(WeatherCheck.notAssessed());

        service.reconcileDaily();

        assertThat(resolvedIds()).containsExactly(1L);
    }

    @Test
    void daily_newerSoilReport_resolvesTheExpiredAlert() {
        Alert alert = withId(Alert.soilReportExpired(soilReport(10, LocalDate.of(2024, 3, 10)), 24), 5);
        openAlerts(alert);
        when(soil.findLatestReports()).thenReturn(List.of(soilReport(10, LocalDate.of(2026, 11, 1))));

        service.reconcileDaily();

        assertThat(resolvedIds()).containsExactly(5L);
    }

    @Test
    void daily_pagesThroughOpenAlerts_untilTheLastPageIsEmpty() {
        var op1 = operation(1, OperationType.SPRAYING, TODAY.minusDays(3));
        Alert first = withId(Alert.overdueOperation(op1, TODAY), 1);
        when(find.findOpenAfterId(eq(0L), anyInt())).thenReturn(List.of(first));
        when(find.findOpenAfterId(eq(1L), anyInt())).thenReturn(List.of());
        when(pending.findPendingByIds(anyCollection())).thenReturn(List.of());

        int resolved = service.reconcileDaily();

        verify(find).findOpenAfterId(eq(1L), anyInt());
        assertThat(resolved).isZero(); // o mock de resolveAll devolve 0; o que importa é a leitura em páginas
        assertThat(resolvedIds()).containsExactly(1L);
    }

    @Test
    void daily_aPageThatFails_doesNotStopTheNextOnes() {
        var op = operation(1, OperationType.SPRAYING, TODAY.minusDays(3));
        when(find.findOpenAfterId(eq(0L), anyInt())).thenReturn(List.of(withId(Alert.overdueOperation(op, TODAY), 1)));
        when(find.findOpenAfterId(eq(1L), anyInt())).thenReturn(List.of());
        when(pending.findPendingByIds(anyCollection())).thenThrow(new IllegalStateException("banco fora"));

        assertThat(service.reconcileDaily()).isZero();
    }

    @Test
    void daily_sameSoilReport_keepsTheAlert() {
        Alert alert = withId(Alert.soilReportExpired(soilReport(10, LocalDate.of(2024, 3, 10)), 24), 5);
        openAlerts(alert);
        when(soil.findLatestReports()).thenReturn(List.of(soilReport(10, LocalDate.of(2024, 3, 10))));

        service.reconcileDaily();

        verify(update, never()).resolveAll(eq(List.of(5L)), any());
    }

    @Test
    void onRead_plantingMovedInsideTheZarcWindow_resolvesTheZarcAlert() {
        Alert alert = withId(Alert.zarcPlantingOutOfWindow(planting(7, TODAY.plusDays(20), true)), 300);
        when(find.findOpenByUserId("ana")).thenReturn(List.of(alert));
        // a data mudou para dentro da janela: o retrato novo diz IN_WINDOW
        when(pending.findPendingByIds(anyCollection())).thenReturn(List.of(planting(7, TODAY.plusDays(25), false)));

        service.reconcileOnRead("ana");

        assertThat(resolvedIds()).containsExactly(300L);
    }

    @Test
    void onRead_plantingRescheduledToAnotherOutOfWindowDate_resolvesTheOldAlert() {
        Alert alert = withId(Alert.zarcPlantingOutOfWindow(planting(7, TODAY.plusDays(20), true)), 301);
        when(find.findOpenByUserId("ana")).thenReturn(List.of(alert));
        when(pending.findPendingByIds(anyCollection())).thenReturn(List.of(planting(7, TODAY.plusDays(30), true)));

        service.reconcileOnRead("ana");

        assertThat(resolvedIds()).containsExactly(301L);
    }

    @Test
    void onRead_plantingFinalizedOrRemoved_resolvesTheZarcAlert() {
        Alert alert = withId(Alert.zarcPlantingOutOfWindow(planting(7, TODAY.plusDays(20), true)), 302);
        when(find.findOpenByUserId("ana")).thenReturn(List.of(alert));
        when(pending.findPendingByIds(anyCollection())).thenReturn(List.of());

        service.reconcileOnRead("ana");

        assertThat(resolvedIds()).containsExactly(302L);
    }

    @Test
    void onRead_plantingStillOutOfWindowOnTheSameDate_keepsTheAlertOpen() {
        Alert alert = withId(Alert.zarcPlantingOutOfWindow(planting(7, TODAY.plusDays(20), true)), 303);
        when(find.findOpenByUserId("ana")).thenReturn(List.of(alert));
        when(pending.findPendingByIds(anyCollection())).thenReturn(List.of(planting(7, TODAY.plusDays(20), true)));

        service.reconcileOnRead("ana");

        verify(update, never()).resolveAll(any(), any());
    }
}
