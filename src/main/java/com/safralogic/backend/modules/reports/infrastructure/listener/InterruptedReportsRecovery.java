package com.safralogic.backend.modules.reports.infrastructure.listener;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.reports.domain.port.InterruptedReportPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * No início do servidor e a cada 5 minutos, marca FAILED (INTERRUPTED) o pedido que ficou em GENERATING: o evento que o
 * montaria vivia na memória do servidor que parou. Sem isto, a tela mostraria "gerando" para sempre.
 *
 * <p>Só os de mais de 10 minutos: num deploy com duas instâncias no ar ao mesmo tempo, o pedido recente
 * pode estar sendo montado pela outra (ou por esta mesma instância, na varredura periódica). A pior montagem esperada é a com IA presa no prazo de leitura do
 * cliente HTTP (spring.http.client.read-timeout=300s): 10 minutos ficam acima disso com folga.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InterruptedReportsRecovery {

    static final Duration STALE_AFTER = Duration.ofMinutes(10);

    private final InterruptedReportPort interruptedReportPort;
    private final Clock clock;

    /**
     * Na subida e a cada 5 minutos. Só na subida, um pedido preso depois dela (falta de memória, banco
     * fora na hora de gravar a falha) segurava o limite de 3 por pessoa até o próximo reinício.
     */
    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(initialDelay = 300_000, fixedDelay = 300_000)
    public void failInterruptedReports() {
        int failed = interruptedReportPort.failGeneratingCreatedBefore(LocalDateTime.now(clock).minus(STALE_AFTER));
        if (failed > 0) {
            log.warn("{} relatório(s) interrompido(s) por reinício marcado(s) como falho(s)", failed);
        }
    }
}
