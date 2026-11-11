package com.safralogic.backend.modules.sync.infrastructure.tombstone;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.sync.application.service.PurgeExpiredTombstonesService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Rotina diária (3h30, horário de Brasília) que apaga as lápides vencidas. Idempotente: com mais de uma
 * instância, a segunda execução apenas não encontra nada a apagar. Falha não derruba a aplicação; tenta
 * de novo no dia seguinte, e o atraso só custa espaço em tabela.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SyncTombstonePurgeJob {

    private final PurgeExpiredTombstonesService purgeService;

    @Scheduled(cron = "0 30 3 * * *", zone = "America/Sao_Paulo")
    public void purgeExpiredTombstones() {
        try {
            purgeService.purge();
        } catch (RuntimeException e) {
            log.error("context=SyncTombstonePurgeJob, action=purge, result=failed", e);
        }
    }
}
