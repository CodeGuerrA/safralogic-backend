package com.safralogic.backend.modules.alert.application.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.alert.domain.entity.Alert;
import com.safralogic.backend.modules.alert.domain.port.AlertResolver;
import com.safralogic.backend.modules.alert.domain.port.OpenAlertsReader;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Tira da lista de abertos o alerta cuja causa deixou de existir.
 *
 * Dois momentos, de propósito. Na leitura ({@link #reconcileOnRead}), só o que se confere com uma consulta
 * barata por id: operação finalizada, excluída ou reagendada. Assim quem finaliza a operação e abre o painel
 * já vê o alerta sumir, sem esperar a rotina e sem consultar previsão a cada abertura do painel. Na
 * rotina diária ({@link #reconcileDaily}), o que é mais caro: reavaliar o clima e conferir laudo novo.
 * Cada causa tem o seu {@link StaleAlertDetector}; este serviço só percorre os abertos e resolve.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReconcileAlertsService {

    private static final int PAGE_SIZE = 500;

    private final OpenAlertsReader openAlerts;
    private final AlertResolver alertResolver;
    private final List<StaleAlertDetector> detectors;
    private final Clock clock;

    public int reconcileOnRead(String userId) {
        List<Alert> open = openAlerts.findOpenByUserId(userId);
        LocalDate today = LocalDate.now(clock);
        List<Long> stale = new ArrayList<>();
        for (StaleAlertDetector detector : detectors) {
            stale.addAll(detector.findStaleOnRead(open, today));
        }
        return resolveStale(stale);
    }

    /**
     * Passa por todos os abertos do sistema, {@value #PAGE_SIZE} por vez (por id crescente), sem carregar a
     * tabela inteira. Uma página que falha vai para o log e a seguinte continua: o que ficou sem conferir é
     * conferido amanhã.
     */
    public int reconcileDaily() {
        LocalDate today = LocalDate.now(clock);
        List<StaleAlertDetector.DailyPass> passes = detectors.stream().map(d -> d.beginDailyPass(today)).toList();
        int resolved = 0;
        int seen = 0;
        long afterId = 0;
        while (true) {
            List<Alert> page = openAlerts.findOpenAfterId(afterId, PAGE_SIZE);
            if (page.isEmpty()) {
                break;
            }
            afterId = page.get(page.size() - 1).getId();
            seen += page.size();
            try {
                List<Long> stale = new ArrayList<>();
                for (StaleAlertDetector.DailyPass pass : passes) {
                    stale.addAll(pass.findStale(page));
                }
                resolved += resolveStale(stale);
            } catch (RuntimeException e) {
                log.warn("context=ReconcileAlertsService, action=reconcileDaily, result=pageFailed, afterId={}", afterId, e);
            }
        }
        log.info("context=ReconcileAlertsService, action=reconcileDaily, open={}, resolved={}", seen, resolved);
        return resolved;
    }

    private int resolveStale(List<Long> alertIds) {
        if (alertIds.isEmpty()) {
            return 0;
        }
        return alertResolver.resolveAll(alertIds, LocalDateTime.now(clock));
    }
}
