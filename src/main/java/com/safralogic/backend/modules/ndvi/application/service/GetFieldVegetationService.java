package com.safralogic.backend.modules.ndvi.application.service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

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
import com.safralogic.backend.modules.ndvi.domain.model.AreaReading;
import com.safralogic.backend.modules.ndvi.domain.model.ReadingArea;
import com.safralogic.backend.modules.ndvi.domain.model.SatelliteScene;
import com.safralogic.backend.modules.ndvi.domain.model.VegetationObservation;
import com.safralogic.backend.modules.ndvi.domain.model.VegetationSource;
import com.safralogic.backend.modules.ndvi.domain.port.SatelliteScenePort;
import com.safralogic.backend.modules.ndvi.domain.port.UserQuotaPort;
import com.safralogic.backend.modules.ndvi.domain.service.ReadingAreaCalculator;
import com.safralogic.backend.modules.ndvi.domain.service.SpectralIndexCalculator;
import com.safralogic.backend.modules.ndvi.infrastructure.config.NdviProperties;
import com.safralogic.backend.shared.util.BrazilDateTime;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Série de vigor (NDVI e EVI) do talhão na safra atual e na anterior.
 *
 * <p>A posse é a do módulo field: {@code findFieldById} só devolve talhão da conta e responde 404 aos demais,
 * então um {@code fieldId} alheio nunca chega ao provedor.
 *
 * <p>O satélite lê um quadrado em volta do ponto ({@link ReadingAreaCalculator}), não um pixel só. Cada imagem é uma leitura no provedor, assíncrona (a porta guarda o futuro em voo no cache e roda no pool
 * limitado). O pedido espera só até o prazo. Cada cena termina em um de três estados:
 * <ul>
 * <li>lida: entra na série;</li>
 * <li>falhou: o provedor recusou ou quebrou, não adianta esperar (conta em {@code scenesFailed});</li>
 * <li>pendente: ainda em voo, esperando vaga (fila cheia, teto do usuário) ou além do prazo. Só ela deixa a série
 * {@code partial}, e a tela volta a perguntar.</li>
 * </ul>
 * Com cena pendente a resposta é AVAILABLE e parcial. UNAVAILABLE só quando o provedor está em pausa (429 ou 503),
 * o catálogo falhou, ou todas as leituras falharam: nunca vira "sem imagem" nem "lavoura boa".
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GetFieldVegetationService {

    private final FieldModuleFacade fieldModuleFacade;
    private final CycleModuleFacade cycleModuleFacade;
    private final SatelliteScenePort scenePort;
    private final ObservationPeriodResolver periodResolver;
    private final SpectralIndexCalculator calculator;
    private final ReadingAreaCalculator areaCalculator;
    private final UserQuotaPort quota;
    private final NdviProperties properties;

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
        if (!quota.tryAcquireRequest(userId)) {
            throw new NdviBusinessException(NdviErrorCode.NDVI_TOO_MANY_REQUESTS, "Muitos pedidos");
        }
        if (scenePort.isPaused()) {
            return providerFailed(source, now);
        }

        LocalDate today = BrazilDateTime.nowDate();
        Periods periods = resolvePeriods(fieldId, userId, from, to, today);
        GeoPoint point = new GeoPoint(field.getLatitude(), field.getLongitude());
        ReadingArea area = areaCalculator.around(point, field.getArea());
        Instant deadline = now.plus(Duration.ofSeconds(properties.requestDeadlineSeconds()));

        Optional<PeriodSeries> current = readPeriod(point, area, periods.current(), userId, deadline);
        if (current.isEmpty()) {
            return providerFailed(source, now);
        }
        PeriodSeries currentSeries = current.get();
        if (currentSeries.scenesTotal() > 0 && currentSeries.scenesRead() == 0
                && currentSeries.scenesPending() == 0) {
            // Todas as leituras falharam: provedor fora ou limitando. "Sem imagens" seria mentira.
            return providerFailed(source, now);
        }
        // O período anterior só é disparado depois de o atual dar certo: não gasta chamada à toa.
        PeriodSeries previousSeries = periods.previous() == null ? null
                : readPeriod(point, area, periods.previous(), userId, deadline).orElse(null);
        return FieldVegetation.available(source, area, currentSeries, previousSeries, now);
    }

    private Periods resolvePeriods(Long fieldId, String userId, LocalDate from, LocalDate to, LocalDate today) {
        int maxDays = properties.maxWindowDays();
        if (from != null || to != null) {
            if (from == null || to == null || from.isAfter(to) || from.plusDays(maxDays).isBefore(to)) {
                throw new NdviBusinessException(NdviErrorCode.NDVI_INVALID_PERIOD, "Período inválido");
            }
            return periodResolver.fromRange(from, to, today, maxDays);
        }
        return periodResolver.fromCycles(cycleModuleFacade.listCyclesByField(fieldId, userId), today, maxDays);
    }

    private FieldVegetation providerFailed(VegetationSource source, Instant now) {
        return FieldVegetation.unavailable(VegetationAvailability.UNAVAILABLE,
                "Não foi possível consultar o satélite agora. Tente de novo em alguns minutos.", source, now);
    }

    /** Vazio quando o catálogo falhou ou não respondeu no prazo; senão a série, com o que já foi lido. */
    private Optional<PeriodSeries> readPeriod(GeoPoint point, ReadingArea area, Period period, String userId, Instant deadline) {
        Optional<List<SatelliteScene>> catalog = await(scenePort.findScenes(point, period.start(), period.end()),
                deadline).flatMap(result -> result);
        if (catalog.isEmpty()) {
            return Optional.empty();
        }
        // O catálogo vem por meses inteiros: fica só o que cai dentro do período.
        List<SatelliteScene> scenes = catalog.get().stream()
                .filter(s -> !s.date().isBefore(period.start()) && !s.date().isAfter(period.end())).toList();
        List<CompletableFuture<Optional<AreaReading>>> reads = scenes.stream()
                .map(scene -> startRead(area, scene, userId)).toList();

        List<VegetationObservation> observations = new ArrayList<>();
        int read = 0;
        int failed = 0;
        for (int i = 0; i < scenes.size(); i++) {
            CompletableFuture<Optional<AreaReading>> future = reads.get(i);
            if (future == null) {
                continue; // sem vaga para este usuário agora: fica pendente
            }
            Optional<Optional<AreaReading>> outcome = await(future, deadline);
            if (outcome.isEmpty()) {
                continue; // prazo, fila cheia ou exceção: pendente, a tela volta a perguntar
            }
            if (outcome.get().isEmpty()) {
                failed++;
                continue;
            }
            read++;
            calculator.observe(scenes.get(i), outcome.get().get()).ifPresent(observations::add);
        }
        observations.sort(Comparator.comparing(VegetationObservation::date));
        return Optional.of(new PeriodSeries(period.label(), period.start(), period.end(),
                List.copyOf(observations), scenes.size(), read, failed));
    }

    /** Dispara a leitura se o usuário tem vaga; nulo quando não tem. A vaga volta quando a leitura termina. */
    private CompletableFuture<Optional<AreaReading>> startRead(ReadingArea area, SatelliteScene scene,
            String userId) {
        if (!quota.tryAcquireRead(userId)) {
            return null;
        }
        CompletableFuture<Optional<AreaReading>> future;
        try {
            future = scenePort.readArea(area, scene);
        } catch (RuntimeException e) {
            quota.releaseRead(userId);
            return CompletableFuture.failedFuture(e);
        }
        future.whenComplete((result, error) -> quota.releaseRead(userId));
        return future;
    }

    /** Resultado do futuro até o prazo; vazio se estourou, se terminou com exceção ou se foi interrompido. */
    private static <T> Optional<T> await(CompletableFuture<T> future, Instant deadline) {
        long remaining = Math.max(0, Duration.between(Instant.now(), deadline).toMillis());
        try {
            return Optional.ofNullable(future.get(remaining, TimeUnit.MILLISECONDS));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (ExecutionException | TimeoutException | RuntimeException e) {
            return Optional.empty();
        }
    }
}
