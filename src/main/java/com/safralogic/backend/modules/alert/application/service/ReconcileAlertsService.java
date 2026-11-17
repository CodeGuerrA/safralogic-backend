package com.safralogic.backend.modules.alert.application.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.alert.domain.entity.Alert;
import com.safralogic.backend.modules.alert.domain.enums.AlertType;
import com.safralogic.backend.modules.alert.domain.model.OperationRef;
import com.safralogic.backend.modules.alert.domain.model.SoilReportRef;
import com.safralogic.backend.modules.alert.domain.model.WeatherCheck;
import com.safralogic.backend.modules.alert.domain.port.AlertFindPort;
import com.safralogic.backend.modules.alert.domain.port.AlertUpdatePort;
import com.safralogic.backend.modules.alert.domain.port.LatestSoilReportsPort;
import com.safralogic.backend.modules.alert.domain.port.OperationWeatherPort;
import com.safralogic.backend.modules.alert.domain.port.PendingOperationsPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Tira da lista de abertos o alerta cuja causa deixou de existir.
 *
 * Dois momentos, de propósito. Na leitura ({@link #reconcileOnRead}), só o que se confere com uma consulta
 * barata por id: operação finalizada, excluída ou reagendada. Assim quem finaliza a operação e abre o painel
 * já vê o alerta sumir, sem esperar a rotina e sem consultar previsão a cada abertura do painel. Na
 * rotina diária ({@link #reconcileDaily}), o que é mais caro: reavaliar o clima e conferir laudo novo.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReconcileAlertsService {

    private static final int PAGE_SIZE = 500;

    private final AlertFindPort findPort;
    private final AlertUpdatePort updatePort;
    private final PendingOperationsPort pendingOperationsPort;
    private final LatestSoilReportsPort soilReportsPort;
    private final OperationWeatherPort weatherPort;
    private final Clock clock;

    public int reconcileOnRead(String userId) {
        List<Alert> open = findPort.findOpenByUserId(userId);
        return resolveStale(staleOperationAlertIds(open, LocalDate.now(clock), false));
    }

    /**
     * Passa por todos os abertos do sistema, {@value #PAGE_SIZE} por vez (por id crescente), sem carregar a
     * tabela inteira. Uma página que falha vai para o log e a seguinte continua: o que ficou sem conferir é
     * conferido amanhã. O laudo mais recente de cada talhão só é lido se houver alerta de laudo aberto.
     */
    public int reconcileDaily() {
        LocalDate today = LocalDate.now(clock);
        Map<Long, SoilReportRef> latestSoil = null;
        int resolved = 0;
        int seen = 0;
        long afterId = 0;
        while (true) {
            List<Alert> page = findPort.findOpenAfterId(afterId, PAGE_SIZE);
            if (page.isEmpty()) {
                break;
            }
            afterId = page.get(page.size() - 1).getId();
            seen += page.size();
            try {
                List<Long> stale = new ArrayList<>(staleOperationAlertIds(page, today, true));
                if (latestSoil == null && page.stream().anyMatch(a -> a.getType() == AlertType.SOIL_REPORT_EXPIRED)) {
                    latestSoil = new HashMap<>();
                    for (SoilReportRef r : soilReportsPort.findLatestReports()) {
                        latestSoil.put(r.fieldId(), r);
                    }
                }
                stale.addAll(staleSoilAlertIds(page, latestSoil));
                resolved += resolveStale(stale);
            } catch (RuntimeException e) {
                log.warn("context=ReconcileAlertsService, action=reconcileDaily, result=pageFailed, afterId={}", afterId, e);
            }
        }
        log.info("context=ReconcileAlertsService, action=reconcileDaily, open={}, resolved={}", seen, resolved);
        return resolved;
    }

    private List<Long> staleOperationAlertIds(List<Alert> open, LocalDate today, boolean checkWeather) {
        List<Alert> operationAlerts = open.stream().filter(a -> a.getOperationId() != null).toList();
        if (operationAlerts.isEmpty()) {
            return List.of();
        }
        Map<Long, OperationRef> pending = pendingOperationsPort
                .findPendingByIds(operationAlerts.stream().map(Alert::getOperationId).distinct().toList())
                .stream().collect(Collectors.toMap(OperationRef::operationId, Function.identity()));

        List<Long> stale = new ArrayList<>();
        for (Alert alert : operationAlerts) {
            OperationRef op = pending.get(alert.getOperationId());
            if (isStale(alert, op, today, checkWeather)) {
                stale.add(alert.getId());
            }
        }
        return stale;
    }

    private boolean isStale(Alert alert, OperationRef op, LocalDate today, boolean checkWeather) {
        if (op == null) {
            return true; // finalizada ou excluída
        }
        if (alert.getType() == AlertType.OVERDUE_OPERATION) {
            // reagendada (para hoje, depois, ou outro dia atrasado): o aviso era de outra data
            return !op.date().isBefore(today) || !op.date().equals(alert.getReferenceDate());
        }
        if (alert.getType() == AlertType.ZARC_PLANTING_OUT_OF_WINDOW) {
            // a data mudou, ou voltou para dentro da janela (retrato novo): o aviso era de outro fato
            return !op.zarcOutOfWindow() || !op.date().equals(alert.getReferenceDate());
        }
        boolean dateChangedOrPast = !op.date().equals(alert.getReferenceDate()) || op.date().isBefore(today);
        if (dateChangedOrPast) {
            return true;
        }
        return checkWeather && safeCheck(op).status() == WeatherCheck.Status.CLEAR;
    }

    private WeatherCheck safeCheck(OperationRef op) {
        try {
            return weatherPort.check(op);
        } catch (RuntimeException e) {
            log.warn("context=ReconcileAlertsService, action=weatherCheck, result=failed, operationId={}", op.operationId(), e);
            return WeatherCheck.notAssessed();
        }
    }

    private List<Long> staleSoilAlertIds(List<Alert> open, Map<Long, SoilReportRef> latest) {
        if (latest == null) {
            return List.of();
        }
        return open.stream()
                .filter(a -> a.getType() == AlertType.SOIL_REPORT_EXPIRED)
                .filter(a -> {
                    SoilReportRef report = latest.get(a.getFieldId());
                    // sem laudo (apagado) ou laudo diferente do que venceu (mais novo, ou o antigo apagado)
                    return report == null || !report.reportDate().equals(a.getReferenceDate());
                })
                .map(Alert::getId)
                .toList();
    }

    private int resolveStale(List<Long> alertIds) {
        if (alertIds.isEmpty()) {
            return 0;
        }
        return updatePort.resolveAll(alertIds, LocalDateTime.now(clock));
    }
}
