package com.safralogic.backend.modules.ndvi.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.application.facade.FieldCyclesFinder;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.application.facade.OwnedFieldFinder;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.ndvi.application.exception.NdviBusinessException;
import com.safralogic.backend.modules.ndvi.domain.enums.ObservationQuality;
import com.safralogic.backend.modules.ndvi.domain.enums.VegetationAvailability;
import com.safralogic.backend.modules.ndvi.domain.model.FieldVegetation;
import com.safralogic.backend.modules.ndvi.domain.model.GeoPoint;
import com.safralogic.backend.modules.ndvi.domain.model.AreaReading;
import com.safralogic.backend.modules.ndvi.domain.model.BandMeans;
import com.safralogic.backend.modules.ndvi.domain.model.ReadingArea;
import com.safralogic.backend.modules.ndvi.domain.model.SatelliteScene;
import com.safralogic.backend.modules.ndvi.domain.model.VegetationSource;
import com.safralogic.backend.modules.ndvi.domain.port.SatelliteScenePort;
import com.safralogic.backend.modules.ndvi.domain.port.UserQuotaPort;
import com.safralogic.backend.modules.ndvi.infrastructure.config.NdviProperties;
import com.safralogic.backend.modules.ndvi.domain.service.ReadingAreaCalculator;
import com.safralogic.backend.modules.ndvi.domain.service.SpectralIndexCalculator;
import com.safralogic.backend.shared.util.BrazilDateTime;

@ExtendWith(MockitoExtension.class)
class GetFieldVegetationServiceTest {

    private static final VegetationSource SOURCE = new VegetationSource("Sentinel-2 L2A", 10);

    @Mock
    private OwnedFieldFinder fieldFinder;
    @Mock
    private FieldCyclesFinder cyclesFinder;
    @Mock
    private SatelliteScenePort scenePort;
    @Mock
    private UserQuotaPort quota;

    private GetFieldVegetationService service;

    @BeforeEach
    void build() {
        buildService(1);
    }

    private void buildService(int deadlineSeconds) {
        NdviProperties properties = new NdviProperties(true, "https://stac.test", "https://data.test",
                "sentinel-2-l2a", 3, 10, 6, 20, 366, 6, deadlineSeconds, 60, 300, 20, 4);
        service = new GetFieldVegetationService(fieldFinder, cyclesFinder, scenePort, new ObservationPeriodResolver(),
                new SpectralIndexCalculator(), new ReadingAreaCalculator(), quota, properties);
        lenient().when(quota.tryAcquireRequest(any())).thenReturn(true);
        lenient().when(quota.tryAcquireRead(any())).thenReturn(true);
    }

    private static <T> CompletableFuture<Optional<T>> done(T value) {
        return CompletableFuture.completedFuture(Optional.of(value));
    }

    private static <T> CompletableFuture<Optional<T>> failed() {
        return CompletableFuture.completedFuture(Optional.empty());
    }

    private static Field located() {
        return Field.builder().id(1L).farmId(2L).latitude(-13.45).longitude(-56.08).build();
    }

    /** Médias de lavoura (1329, 1282, 6933) com a contagem de pixels limpos e com dado do quadrado. */
    private static AreaReading reading(int clearPixels, int validPixels) {
        BandMeans crop = new BandMeans(1329, 1282, 6933);
        return new AreaReading(crop, crop, clearPixels, validPixels);
    }

    private static Cycle activeCycle() {
        return Cycle.builder().name("Soja 2025/26").startDate(BrazilDateTime.nowDate().minusDays(60)).build();
    }

    private static SatelliteScene scene(String id, int daysAgo) {
        return new SatelliteScene(id, BrazilDateTime.nowDate().minusDays(daysAgo), "05.12");
    }

    @Test
    void fieldOfAnotherAccount_neverReachesTheProvider() {
        when(fieldFinder.findFieldById(1L, "user-b")).thenThrow(
                new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 1L));

        assertThrows(FieldNotFoundException.class, () -> service.execute(1L, "user-b", null, null));
        verifyNoInteractions(scenePort);
    }

    @Test
    void disabledFeature_answersDisabledWithoutCallingTheProvider() {
        when(fieldFinder.findFieldById(1L, "user-a")).thenReturn(located());
        when(scenePort.source()).thenReturn(SOURCE);
        when(scenePort.isEnabled()).thenReturn(false);

        FieldVegetation result = service.execute(1L, "user-a", null, null);

        assertThat(result.availability()).isEqualTo(VegetationAvailability.DISABLED);
        verify(scenePort, never()).findScenes(any(), any(), any());
    }

    @Test
    void fieldWithoutPoint_asksToMarkIt() {
        when(fieldFinder.findFieldById(1L, "user-a")).thenReturn(Field.builder().id(1L).farmId(2L).build());
        when(scenePort.source()).thenReturn(SOURCE);
        when(scenePort.isEnabled()).thenReturn(true);

        FieldVegetation result = service.execute(1L, "user-a", null, null);

        assertThat(result.availability()).isEqualTo(VegetationAvailability.NO_LOCATION);
        verify(scenePort, never()).findScenes(any(), any(), any());
    }

    @Test
    void returnsSeriesSortedByDateWithCloudMarked() {
        when(fieldFinder.findFieldById(1L, "user-a")).thenReturn(located());
        when(cyclesFinder.listCyclesByField(1L, "user-a")).thenReturn(List.of(activeCycle()));
        when(scenePort.source()).thenReturn(SOURCE);
        when(scenePort.isEnabled()).thenReturn(true);
        SatelliteScene recent = scene("new", 5);
        SatelliteScene older = scene("old", 20);
        when(scenePort.findScenes(any(GeoPoint.class), any(), any())).thenReturn(done(List.of(recent, older)));
        when(scenePort.readArea(any(), org.mockito.ArgumentMatchers.eq(recent)))
                .thenReturn(done(reading(0, 25)));
        when(scenePort.readArea(any(), org.mockito.ArgumentMatchers.eq(older)))
                .thenReturn(done(reading(25, 25)));

        FieldVegetation result = service.execute(1L, "user-a", null, null);

        assertThat(result.availability()).isEqualTo(VegetationAvailability.AVAILABLE);
        assertThat(result.current().observations()).extracting(o -> o.sceneId()).containsExactly("old", "new");
        assertThat(result.current().observations().get(1).quality()).isEqualTo(ObservationQuality.CLOUDY);
        assertThat(result.current().partial()).isFalse();
        assertThat(result.previous()).isNull();
    }

    private void stubBasics(SatelliteScene... scenes) {
        when(fieldFinder.findFieldById(1L, "user-a")).thenReturn(located());
        when(cyclesFinder.listCyclesByField(1L, "user-a")).thenReturn(List.of(activeCycle()));
        when(scenePort.source()).thenReturn(SOURCE);
        when(scenePort.isEnabled()).thenReturn(true);
        when(scenePort.findScenes(any(), any(), any())).thenReturn(done(List.of(scenes)));
    }

    @Test
    void readsASquareAroundThePoint_sizedByTheAreaOfTheField_andAnswersWithIt() {
        Field small = Field.builder().id(1L).farmId(2L).latitude(-13.45).longitude(-56.08)
                .area(new java.math.BigDecimal("0.5")).build();
        SatelliteScene one = scene("one", 5);
        stubBasics(one);
        when(fieldFinder.findFieldById(1L, "user-a")).thenReturn(small);
        when(scenePort.readArea(any(), any())).thenReturn(done(reading(25, 25)));

        FieldVegetation result = service.execute(1L, "user-a", null, null);

        org.mockito.ArgumentCaptor<ReadingArea> asked = org.mockito.ArgumentCaptor.forClass(ReadingArea.class);
        verify(scenePort).readArea(asked.capture(), org.mockito.ArgumentMatchers.eq(one));
        assertThat(asked.getValue().sideMeters()).isEqualTo(35.0);
        assertThat(asked.getValue().center()).isEqualTo(new GeoPoint(-13.45, -56.08));
        assertThat(result.readingArea()).isEqualTo(asked.getValue());
        assertThat(result.current().observations().get(0).pixels()).isEqualTo(25);
    }

    @Test
    void sceneThatFailedToRead_countsAsFailed_notAsPartial() {
        SatelliteScene good = scene("good", 5);
        SatelliteScene bad = scene("bad", 10);
        stubBasics(good, bad);
        when(scenePort.readArea(any(), org.mockito.ArgumentMatchers.eq(good)))
                .thenReturn(done(reading(25, 25)));
        when(scenePort.readArea(any(), org.mockito.ArgumentMatchers.eq(bad))).thenReturn(failed());

        FieldVegetation result = service.execute(1L, "user-a", null, null);

        assertThat(result.current().partial()).isFalse();
        assertThat(result.current().scenesRead()).isEqualTo(1);
        assertThat(result.current().scenesFailed()).isEqualTo(1);
        assertThat(result.current().observations()).hasSize(1);
    }

    @Test
    void rejectedRead_isPending_andTheResponseIsAvailableAndPartial() {
        SatelliteScene good = scene("good", 5);
        SatelliteScene queued = scene("queued", 10);
        stubBasics(good, queued);
        when(scenePort.readArea(any(), org.mockito.ArgumentMatchers.eq(good)))
                .thenReturn(done(reading(25, 25)));
        when(scenePort.readArea(any(), org.mockito.ArgumentMatchers.eq(queued)))
                .thenReturn(CompletableFuture.failedFuture(new RejectedExecutionException("fila cheia")));

        FieldVegetation result = service.execute(1L, "user-a", null, null);

        assertThat(result.availability()).isEqualTo(VegetationAvailability.AVAILABLE);
        assertThat(result.current().partial()).isTrue();
        assertThat(result.current().scenesFailed()).isZero();
        assertThat(result.current().observations()).hasSize(1);
    }

    @Test
    void everyReadPending_isAvailableAndPartial_notUnavailable() {
        stubBasics(scene("a", 5), scene("b", 10));
        when(scenePort.readArea(any(), any()))
                .thenReturn(CompletableFuture.failedFuture(new RejectedExecutionException("fila cheia")));

        FieldVegetation result = service.execute(1L, "user-a", null, null);

        assertThat(result.availability()).isEqualTo(VegetationAvailability.AVAILABLE);
        assertThat(result.current().partial()).isTrue();
        assertThat(result.current().scenesRead()).isZero();
    }

    @Test
    void slowExecutor_hitsTheDeadlineAndAnswersPartial() {
        buildService(0); // prazo zero: o que ainda não terminou fica pendente
        stubBasics(scene("slow", 5));
        when(scenePort.readArea(any(), any())).thenReturn(new CompletableFuture<>()); // nunca termina

        FieldVegetation result = service.execute(1L, "user-a", null, null);

        assertThat(result.availability()).isEqualTo(VegetationAvailability.AVAILABLE);
        assertThat(result.current().partial()).isTrue();
        assertThat(result.current().scenesRead()).isZero();
    }

    @Test
    void userOverTheReadCap_leavesTheSceneUntouchedAndPending() {
        SatelliteScene one = scene("one", 5);
        stubBasics(one);
        when(quota.tryAcquireRead("user-a")).thenReturn(false);

        FieldVegetation result = service.execute(1L, "user-a", null, null);

        assertThat(result.current().partial()).isTrue();
        verify(scenePort, never()).readArea(any(), any());
    }

    @Test
    void readSlot_isGivenBackWhenTheReadEnds() {
        stubBasics(scene("one", 5));
        when(scenePort.readArea(any(), any())).thenReturn(done(reading(25, 25)));

        service.execute(1L, "user-a", null, null);

        verify(quota).releaseRead("user-a");
    }

    @Test
    void tooManyRequestsFromTheUser_isRejectedBeforeAnyProviderCall() {
        when(fieldFinder.findFieldById(1L, "user-a")).thenReturn(located());
        when(scenePort.source()).thenReturn(SOURCE);
        when(scenePort.isEnabled()).thenReturn(true);
        when(quota.tryAcquireRequest("user-a")).thenReturn(false);

        assertThrows(NdviBusinessException.class, () -> service.execute(1L, "user-a", null, null));
        verify(scenePort, never()).findScenes(any(), any(), any());
    }

    @Test
    void pausedProvider_isUnavailableWithoutCallingIt() {
        when(fieldFinder.findFieldById(1L, "user-a")).thenReturn(located());
        when(scenePort.source()).thenReturn(SOURCE);
        when(scenePort.isEnabled()).thenReturn(true);
        when(scenePort.isPaused()).thenReturn(true);

        assertThat(service.execute(1L, "user-a", null, null).availability())
                .isEqualTo(VegetationAvailability.UNAVAILABLE);
        verify(scenePort, never()).findScenes(any(), any(), any());
    }

    @Test
    void previousPeriod_isOnlyQueriedAfterTheCurrentOneSucceeds() {
        when(fieldFinder.findFieldById(1L, "user-a")).thenReturn(located());
        when(cyclesFinder.listCyclesByField(1L, "user-a")).thenReturn(List.of(activeCycle()));
        when(scenePort.source()).thenReturn(SOURCE);
        when(scenePort.isEnabled()).thenReturn(true);
        when(scenePort.findScenes(any(), any(), any())).thenReturn(failed());

        service.execute(1L, "user-a", null, null);

        verify(scenePort, org.mockito.Mockito.times(1)).findScenes(any(), any(), any());
    }

    @Test
    void providerFailureIsNeverPresentedAsNoImages() {
        when(fieldFinder.findFieldById(1L, "user-a")).thenReturn(located());
        when(cyclesFinder.listCyclesByField(1L, "user-a")).thenReturn(List.of(activeCycle()));
        when(scenePort.source()).thenReturn(SOURCE);
        when(scenePort.isEnabled()).thenReturn(true);
        when(scenePort.findScenes(any(), any(), any())).thenReturn(failed());

        FieldVegetation result = service.execute(1L, "user-a", null, null);

        assertThat(result.availability()).isEqualTo(VegetationAvailability.UNAVAILABLE);
        assertThat(result.current()).isNull();
    }

    @Test
    void allReadsFailing_isUnavailable() {
        when(fieldFinder.findFieldById(1L, "user-a")).thenReturn(located());
        when(cyclesFinder.listCyclesByField(1L, "user-a")).thenReturn(List.of(activeCycle()));
        when(scenePort.source()).thenReturn(SOURCE);
        when(scenePort.isEnabled()).thenReturn(true);
        when(scenePort.findScenes(any(), any(), any())).thenReturn(done(List.of(scene("a", 5))));
        when(scenePort.readArea(any(), any())).thenReturn(failed());

        assertThat(service.execute(1L, "user-a", null, null).availability())
                .isEqualTo(VegetationAvailability.UNAVAILABLE);
    }

    @Test
    void noImagesInThePeriod_isAvailableWithAnEmptySeries() {
        when(fieldFinder.findFieldById(1L, "user-a")).thenReturn(located());
        when(cyclesFinder.listCyclesByField(1L, "user-a")).thenReturn(List.of(activeCycle()));
        when(scenePort.source()).thenReturn(SOURCE);
        when(scenePort.isEnabled()).thenReturn(true);
        when(scenePort.findScenes(any(), any(), any())).thenReturn(done(List.<SatelliteScene>of()));

        FieldVegetation result = service.execute(1L, "user-a", null, null);

        assertThat(result.availability()).isEqualTo(VegetationAvailability.AVAILABLE);
        assertThat(result.current().observations()).isEmpty();
    }

    @Test
    void invalidPeriod_isRejected() {
        when(fieldFinder.findFieldById(1L, "user-a")).thenReturn(located());
        when(scenePort.source()).thenReturn(SOURCE);
        when(scenePort.isEnabled()).thenReturn(true);
        LocalDate day = LocalDate.of(2026, 5, 1);

        assertThrows(NdviBusinessException.class, () -> service.execute(1L, "user-a", day, null));
        assertThrows(NdviBusinessException.class, () -> service.execute(1L, "user-a", day, day.minusDays(1)));
        assertThrows(NdviBusinessException.class, () -> service.execute(1L, "user-a", day, day.plusDays(400)));
    }
}
