package com.safralogic.backend.modules.soilanalysis.application.listener;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import com.safralogic.backend.modules.soilanalysis.application.event.SoilAnalysisUploadedEvent;
import com.safralogic.backend.modules.soilanalysis.application.service.ExtractSoilAnalysisService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Dispara a leitura do laudo depois do commit, fora da requisição.
 *
 * Não há outbox de propósito: a extração é reconstruível do PDF, que continua
 * no storage, e a análise fica visivelmente em PENDING com endpoint para
 * reprocessar. Perder este disparo não gera inconsistência silenciosa.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SoilAnalysisUploadedListener {

    private final ExtractSoilAnalysisService extractService;

    /*
     * fallbackExecution: o upload não roda dentro de transação, e sem ela o
     * @TransactionalEventListener DESCARTA o evento em silêncio — foi o que
     * aconteceu no primeiro E2E: a análise ficou em PENDING para sempre, sem
     * erro nenhum no log. É seguro executar fora de transação aqui porque o
     * savePort.save() já commitou quando o evento é publicado.
     *
     * Não resolver isto pondo @Transactional no upload é deliberado: aquele
     * método sobe o PDF para o MinIO, e prender I/O externo dentro de uma
     * transação de banco segura conexão à toa e ainda deixaria objeto órfão
     * no storage num rollback.
     */
    @Async("soilAnalysisTaskExecutor")
    @TransactionalEventListener(fallbackExecution = true)
    public void onSoilAnalysisUploaded(SoilAnalysisUploadedEvent evento) {
        log.info("Iniciando extração do laudo: analiseId={}", evento.soilAnalysisId());
        extractService.execute(evento.soilAnalysisId(), evento.userId());
    }
}
