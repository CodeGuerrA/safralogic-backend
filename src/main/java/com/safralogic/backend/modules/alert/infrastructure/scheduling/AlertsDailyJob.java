package com.safralogic.backend.modules.alert.infrastructure.scheduling;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.alert.application.service.GenerateAlertsService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Rotina de hora em hora (horário de Brasília): gera e resolve os alertas.
 *
 * Não usa trava de agendamento (ShedLock não existe no projeto): a rotina é idempotente pela chave única do
 * alerta, então duas instâncias só repetem a leitura (a previsão vem do cache). Falha não derruba a
 * aplicação: o erro vai para o log e o job tenta de novo na hora seguinte.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlertsDailyJob {

    private final GenerateAlertsService generateAlertsService;

    @Scheduled(cron = "${alerts.job.cron:0 0 * * * *}", zone = "America/Sao_Paulo")
    public void run() {
        try {
            generateAlertsService.execute();
        } catch (RuntimeException e) {
            log.error("context=AlertsDailyJob, action=run, result=failed", e);
        }
    }
}
