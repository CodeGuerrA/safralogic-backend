package com.safralogic.backend.modules.ndvi.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executor;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacade;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.ndvi.application.exception.NdviBusinessException;
import com.safralogic.backend.modules.ndvi.domain.enums.ObservationQuality;
import com.safralogic.backend.modules.ndvi.domain.enums.VegetationAvailability;
import com.safralogic.backend.modules.ndvi.domain.model.FieldVegetation;
import com.safralogic.backend.modules.ndvi.domain.model.GeoPoint;
import com.safralogic.backend.modules.ndvi.domain.model.PixelReading;
import com.safralogic.backend.modules.ndvi.domain.model.SatelliteScene;
import com.safralogic.backend.modules.ndvi.domain.model.VegetationSource;
import com.safralogic.backend.modules.ndvi.domain.port.SatelliteScenePort;
import com.safralogic.backend.modules.ndvi.domain.service.SpectralIndexCalculator;
import com.safralogic.backend.shared.util.BrazilDateTime;

@ExtendWith(MockitoExtension.class)
class GetFieldVegetationServiceTest {

    private static final VegetationSource SOURCE = new VegetationSource("Sentinel-2 L2A", 10);

    @Mock
    private FieldModuleFacade fieldFacade;
    @Mock
    private CycleModuleFacade cycleFacade;
    @Mock
    private SatelliteScenePort scenePort;

    private GetFieldVegetationService service;

    @BeforeEach
    void build() {
        Executor direct = Runnable::run;
        service = new GetFieldVegetationService(fieldFacade, cycleFacade, scenePort, new ObservationPeriodResolver(),
                new SpectralIndexCalculator(), direct, 5, 366);
    }

    private static Field located() {
        return Field.builder().id(1L).farmId(2L).latitude(-13.45).longitude(-56.08).build();
    }

    private static Cycle activeCycle() {
        return Cycle.builder().name("Soja 2025/26").startDate(BrazilDateTime.nowDate().minusDays(60)).build();
    }

    private static SatelliteScene scene(String id, int daysAgo) {
        return new SatelliteScene(id, BrazilDateTime.nowDate().minusDays(daysAgo), "05.12");
    }

    @Test
    void fieldOfAnotherAccount_neverReachesTheProvider() {
        when(fieldFacade.findFieldById(1L, "user-b")).thenThrow(
                new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 1L));

        assertThrows(FieldNotFoundException.class, () -> service.execute(1L, "user-b", null, null));
        verifyNoInteractions(scenePort);
    }

    @Test
    void disabledFeature_answersDisabledWithoutCallingTheProvider() {
        when(fieldFacade.findFieldById(1L, "user-a")).thenReturn(located());
        when(scenePort.source()).thenReturn(SOURCE);
        when(scenePort.isEnabled()).thenReturn(false);

        FieldVegetation result = service.execute(1L, "user-a", null, null);

        assertThat(result.availability()).isEqualTo(VegetationAvailability.DISABLED);
        verify(scenePort, never()).findScenes(any(), any(), any());
    }

    @Test
    void fieldWithoutPoint_asksToMarkIt() {
        when(fieldFacade.findFieldById(1L, "user-a")).thenReturn(Field.builder().id(1L).farmId(2L).build());
        when(scenePort.source()).thenReturn(SOURCE);
        when(scenePort.isEnabled()).thenReturn(true);

        FieldVegetation result = service.execute(1L, "user-a", null, null);

        assertThat(result.availability()).isEqualTo(VegetationAvailability.NO_LOCATION);
        verify(scenePort, never()).findScenes(any(), any(), any());
    }

    @Test
    void returnsSeriesSortedByDateWithCloudMarked() {
        when(fieldFacade.findFieldById(1L, "user-a")).thenReturn(located());
        when(cycleFacade.listCyclesByField(1L, "user-a")).thenReturn(List.of(activeCycle()));
        when(scenePort.source()).thenReturn(SOURCE);
        when(scenePort.isEnabled()).thenReturn(true);
        SatelliteScene recent = scene("new", 5);
        SatelliteScene older = scene("old", 20);
        when(scenePort.findScenes(any(GeoPoint.class), any(), any())).thenReturn(Optional.of(List.of(recent, older)));
        when(scenePort.readPixel(any(), org.mockito.ArgumentMatchers.eq(recent)))
                .thenReturn(Optional.of(new PixelReading(1329, 1282, 6933, 9)));
        when(scenePort.readPixel(any(), org.mockito.ArgumentMatchers.eq(older)))
                .thenReturn(Optional.of(new PixelReading(1329, 1282, 6933, 4)));

        FieldVegetation result = service.execute(1L, "user-a", null, null);

        assertThat(result.availability()).isEqualTo(VegetationAvailability.AVAILABLE);
        assertThat(result.current().observations()).extracting(o -> o.sceneId()).containsExactly("old", "new");
        assertThat(result.current().observations().get(1).quality()).isEqualTo(ObservationQuality.CLOUDY);
        assertThat(result.current().partial()).isFalse();
        assertThat(result.previous()).isNull();
    }

    @Test
    void sceneThatFailedToRead_makesTheSeriesPartial() {
        when(fieldFacade.findFieldById(1L, "user-a")).thenReturn(located());
        when(cycleFacade.listCyclesByField(1L, "user-a")).thenReturn(List.of(activeCycle()));
        when(scenePort.source()).thenReturn(SOURCE);
        when(scenePort.isEnabled()).thenReturn(true);
        SatelliteScene good = scene("good", 5);
        SatelliteScene bad = scene("bad", 10);
        when(scenePort.findScenes(any(), any(), any())).thenReturn(Optional.of(List.of(good, bad)));
        when(scenePort.readPixel(any(), org.mockito.ArgumentMatchers.eq(good)))
                .thenReturn(Optional.of(new PixelReading(1329, 1282, 6933, 4)));
        when(scenePort.readPixel(any(), org.mockito.ArgumentMatchers.eq(bad))).thenReturn(Optional.empty());

        FieldVegetation result = service.execute(1L, "user-a", null, null);

        assertThat(result.current().partial()).isTrue();
        assertThat(result.current().scenesRead()).isEqualTo(1);
        assertThat(result.current().observations()).hasSize(1);
    }

    @Test
    void providerFailureIsNeverPresentedAsNoImages() {
        when(fieldFacade.findFieldById(1L, "user-a")).thenReturn(located());
        when(cycleFacade.listCyclesByField(1L, "user-a")).thenReturn(List.of(activeCycle()));
        when(scenePort.source()).thenReturn(SOURCE);
        when(scenePort.isEnabled()).thenReturn(true);
        when(scenePort.findScenes(any(), any(), any())).thenReturn(Optional.empty());

        FieldVegetation result = service.execute(1L, "user-a", null, null);

        assertThat(result.availability()).isEqualTo(VegetationAvailability.UNAVAILABLE);
        assertThat(result.current()).isNull();
    }

    @Test
    void allReadsFailing_isUnavailable() {
        when(fieldFacade.findFieldById(1L, "user-a")).thenReturn(located());
        when(cycleFacade.listCyclesByField(1L, "user-a")).thenReturn(List.of(activeCycle()));
        when(scenePort.source()).thenReturn(SOURCE);
        when(scenePort.isEnabled()).thenReturn(true);
        when(scenePort.findScenes(any(), any(), any())).thenReturn(Optional.of(List.of(scene("a", 5))));
        when(scenePort.readPixel(any(), any())).thenReturn(Optional.empty());

        assertThat(service.execute(1L, "user-a", null, null).availability())
                .isEqualTo(VegetationAvailability.UNAVAILABLE);
    }

    @Test
    void noImagesInThePeriod_isAvailableWithAnEmptySeries() {
        when(fieldFacade.findFieldById(1L, "user-a")).thenReturn(located());
        when(cycleFacade.listCyclesByField(1L, "user-a")).thenReturn(List.of(activeCycle()));
        when(scenePort.source()).thenReturn(SOURCE);
        when(scenePort.isEnabled()).thenReturn(true);
        when(scenePort.findScenes(any(), any(), any())).thenReturn(Optional.of(List.of()));

        FieldVegetation result = service.execute(1L, "user-a", null, null);

        assertThat(result.availability()).isEqualTo(VegetationAvailability.AVAILABLE);
        assertThat(result.current().observations()).isEmpty();
    }

    @Test
    void invalidPeriod_isRejected() {
        when(fieldFacade.findFieldById(1L, "user-a")).thenReturn(located());
        when(scenePort.source()).thenReturn(SOURCE);
        when(scenePort.isEnabled()).thenReturn(true);
        LocalDate day = LocalDate.of(2026, 5, 1);

        assertThrows(NdviBusinessException.class, () -> service.execute(1L, "user-a", day, null));
        assertThrows(NdviBusinessException.class, () -> service.execute(1L, "user-a", day, day.minusDays(1)));
        assertThrows(NdviBusinessException.class, () -> service.execute(1L, "user-a", day, day.plusDays(400)));
    }
}
