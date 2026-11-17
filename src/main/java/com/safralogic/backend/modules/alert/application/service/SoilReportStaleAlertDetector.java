package com.safralogic.backend.modules.alert.application.service;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.alert.domain.entity.Alert;
import com.safralogic.backend.modules.alert.domain.enums.AlertType;
import com.safralogic.backend.modules.alert.domain.model.SoilReportRef;
import com.safralogic.backend.modules.alert.domain.port.LatestSoilReportsPort;

import lombok.RequiredArgsConstructor;

/**
 * Os alertas de laudo vencido que perderam a causa: o laudo foi apagado ou há um laudo mais novo. Só a rotina
 * diária confere; na leitura não há consulta barata por id para isto.
 */
@Order(2)
@Component
@RequiredArgsConstructor
public class SoilReportStaleAlertDetector implements StaleAlertDetector {

    private final LatestSoilReportsPort soilReports;

    @Override
    public List<Long> findStaleOnRead(List<Alert> open, LocalDate today) {
        return List.of();
    }

    @Override
    public DailyPass beginDailyPass(LocalDate today) {
        return new DailyPass() {
            // O laudo mais recente de cada talhão só é lido se houver alerta de laudo aberto, e uma vez só.
            private Map<Long, SoilReportRef> latest;

            @Override
            public List<Long> findStale(List<Alert> page) {
                if (latest == null && page.stream().anyMatch(a -> a.getType() == AlertType.SOIL_REPORT_EXPIRED)) {
                    // Só vira o mapa do dia depois de lido por inteiro: leitura que falha não pode virar "sem laudo".
                    Map<Long, SoilReportRef> loaded = new HashMap<>();
                    for (SoilReportRef r : soilReports.findLatestReports()) {
                        loaded.put(r.fieldId(), r);
                    }
                    latest = loaded;
                }
                return staleSoilAlertIds(page, latest);
            }
        };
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
}
