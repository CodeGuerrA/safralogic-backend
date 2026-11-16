package com.safralogic.backend.modules.ndvi.application.service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacade;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.ndvi.application.exception.NdviBusinessException;
import com.safralogic.backend.modules.ndvi.application.service.ObservationPeriodResolver.Period;
import com.safralogic.backend.modules.ndvi.application.service.ObservationPeriodResolver.Periods;
import com.safralogic.backend.modules.ndvi.domain.enums.NdviErrorCode;
import com.safralogic.backend.modules.ndvi.domain.enums.VegetationAvailability;
import com.safralogic.backend.modules.ndvi.domain.model.FieldVegetation;
import com.safralogic.backend.modules.ndvi.domain.model.GeoPoint;
import com.safralogic.backend.modules.ndvi.domain.model.PeriodSeries;
import com.safralogic.backend.modules.ndvi.domain.model.SatelliteScene;
import com.safralogic.backend.modules.ndvi.domain.model.VegetationObservation;
import com.safralogic.backend.modules.ndvi.domain.model.VegetationSource;
import com.safralogic.backend.modules.ndvi.domain.port.SatelliteScenePort;
import com.safralogic.backend.modules.ndvi.domain.service.SpectralIndexCalculator;
import com.safralogic.backend.shared.util.BrazilDateTime;

import lombok.extern.slf4j.Slf4j;

/**
 * Série de vigor (NDVI e EVI) do talhão na safra atual e na anterior.
 *
 * <p>A posse é a do módulo field: {@code findFieldById} só devolve talhão da conta e responde 404 aos demais,
 * então um {@code fieldId} alheio nunca chega ao provedor.
 *
 * <p>Cada imagem vira uma leitura no provedor (cache e limite ficam na porta). As leituras rodam num pool
 * limitado e o pedido espera só até o prazo: o que não deu tempo continua em segundo plano e cai no cache,
 * e a resposta sai com {@code partial} para a tela voltar a perguntar. Falha do provedor nunca vira "sem
 * imagem" nem "lavoura boa": vira UNAVAILABLE.
 */
@Slf4j
@Service
public class GetFieldVegetationService {

    private final FieldModuleFacade fieldModuleFacade;
    private final CycleModuleFacade cycleModuleFacade;
    private final SatelliteScenePort scenePort;
    private final ObservationPeriodResolver periodResolver;
    private final SpectralIndexCalculator calculator;
    private final Executor readExecutor;
    private final Duration readDeadline;
    private final int maxWindowDays;

    public GetFieldVegetationService(FieldModuleFacade fieldModuleFacade, CycleModuleFacade cycleModuleFacade,
            SatelliteScenePort scenePort, ObservationPeriodResolver periodResolver,
            SpectralIndexCalculator calculator, @Qualifier("ndviReadExecutor") Executor readExecutor,
            @Value("${ndvi.request-deadline-seconds}") long deadlineSeconds,
            @Value("${ndvi.max-window-days}") int maxWindowDays) {
        this.fieldModuleFacade = fieldModuleFacade;
        this.cycleModuleFacade = cycleModuleFacade;
        this.scenePort = scenePort;
        this.periodResolver = periodResolver;
        this.calculator = calculator;
        this.readExecutor = readExecutor;
        this.readDeadline = Duration.ofSeconds(deadlineSeconds);
        this.maxWindowDays = maxWindowDays;
    }

    /** @param from início da janela pedida, ou nulo para a safra atual; vem junto com {@code to} */
    public FieldVegetation execute(Long fieldId, String userId, LocalDate from, LocalDate to) {
        Field field = fieldModuleFacade.findFieldById(fieldId, userId);
        Instant now = Instant.now();
        VegetationSource source = scenePort.source();

        if (!scenePort.isEnabled()) {
            return FieldVegetation.unavailable(VegetationAvailability.DISABLED,
                    "O índice de vegetação está desligado neste ambiente. Peça ao administrador para ligá-lo.",
                    source, now);
        }
        if (!field.hasLocation()) {
            return FieldVegetation.unavailable(VegetationAvailability.NO_LOCATION,
                    "Marque o ponto do talhão no mapa para ver o vigor da lavoura.", source, now);
        }

        LocalDate today = BrazilDateTime.nowDate();
        Periods periods = resolvePeriods(fieldId, userId, from, to, today);
        GeoPoint point = new GeoPoint(field.getLatitude(), field.getLongitude());
        Instant deadline = now.plus(readDeadline);

        Optional<PeriodRead> current = startReading(point, periods.current());
        Optional<PeriodRead> previous = periods.previous() == null ? Optional.empty()
                : startReading(point, periods.previous());
        if (current.isEmpty()) {
            return providerFailed(source, now);
        }

        PeriodSeries currentSeries = current.get().collect(deadline);
        if (currentSeries.scenesTotal() > 0 && currentSeries.scenesRead() == 0) {
            // Nenhuma leitura deu certo: provedor fora ou limitando. Mostrar "sem imagens" seria mentira.
            return providerFailed(source, now);
        }
        PeriodSeries previousSeries = previous.map(read -> read.collect(deadline)).orElse(null);
        return FieldVegetation.available(source, currentSeries, previousSeries, now);
    }

    private Periods resolvePeriods(Long fieldId, String userId, LocalDate from, LocalDate to, LocalDate today) {
        if (from != null || to != null) {
            if (from == null || to == null || from.isAfter(to)
                    || from.plusDays(maxWindowDays).isBefore(to)) {
                throw new NdviBusinessException(NdviErrorCode.NDVI_INVALID_PERIOD, "Período inválido");
            }
            return periodResolver.fromRange(from, to, today, maxWindowDays);
        }
        return periodResolver.fromCycles(cycleModuleFacade.listCyclesByField(fieldId, userId), today,
                maxWindowDays);
    }

    private FieldVegetation providerFailed(VegetationSource source, Instant now) {
        return FieldVegetation.unavailable(VegetationAvailability.UNAVAILABLE,
                "Não foi possível consultar o satélite agora. Tente de novo em alguns minutos.",
                source, now);
    }

    /** Lista as cenas do período e dispara as leituras; vazio quando o catálogo falhou. */
    private Optional<PeriodRead> startReading(GeoPoint point, Period period) {
        Optional<List<SatelliteScene>> scenes = scenePort.findScenes(point, period.start(), period.end());
        if (scenes.isEmpty()) {
            return Optional.empty();
        }
        List<CompletableFuture<Reading>> futures = scenes.get().stream()
                .map(scene -> CompletableFuture.supplyAsync(() -> read(point, scene), readExecutor)
                        .exceptionally(e -> Reading.FAILED))
                .toList();
        return Optional.of(new PeriodRead(period, futures));
    }

    private Reading read(GeoPoint point, SatelliteScene scene) {
        return scenePort.readPixel(point, scene)
                .map(pixel -> new Reading(true, calculator.observe(scene, pixel)))
                .orElse(Reading.FAILED);
    }

    private record Reading(boolean done, Optional<VegetationObservation> observation) {
        static final Reading FAILED = new Reading(false, Optional.empty());
    }

    private record PeriodRead(Period period, List<CompletableFuture<Reading>> futures) {

        PeriodSeries collect(Instant deadline) {
            List<VegetationObservation> observations = new ArrayList<>();
            int read = 0;
            for (CompletableFuture<Reading> future : futures) {
                long remaining = Math.max(0, Duration.between(Instant.now(), deadline).toMillis());
                try {
                    Reading reading = future.get(remaining, TimeUnit.MILLISECONDS);
                    if (reading.done()) {
                        read++;
                        reading.observation().ifPresent(observations::add);
                    }
                } catch (Exception e) {
                    if (e instanceof InterruptedException) {
                        Thread.currentThread().interrupt();
                    }
                    // Prazo estourado ou leitura que quebrou: a cena fica de fora e conta como não lida.
                }
            }
            observations.sort(Comparator.comparing(VegetationObservation::date));
            return new PeriodSeries(period.label(), period.start(), period.end(), List.copyOf(observations),
                    futures.size(), read);
        }
    }
}
