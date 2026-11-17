package com.safralogic.backend.modules.alert.application.service;

import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.alert.domain.entity.Alert;
import com.safralogic.backend.modules.alert.domain.model.SoilReportRef;
import com.safralogic.backend.modules.alert.domain.port.LatestSoilReportsPort;
import com.safralogic.backend.modules.alert.domain.service.SoilReportExpiryRule;

import lombok.RequiredArgsConstructor;

/** Os alertas que nascem do laudo de solo mais recente de cada talhão quando ele já passou do prazo. */
@Order(2)
@Component
@RequiredArgsConstructor
public class SoilReportAlertCandidateSource implements AlertCandidateSource {

    private final LatestSoilReportsPort soilReports;
    private final SoilReportExpiryRule expiryRule;

    @Override
    public String phase() {
        return "soilReports";
    }

    @Override
    public void forEachCandidate(LocalDate today, Consumer<Alert> sink) {
        emitExpired(soilReports.findLatestReports(), today, sink);
    }

    @Override
    public void forEachCandidateOf(String userId, LocalDate today, Consumer<Alert> sink) {
        emitExpired(soilReports.findLatestReports(userId), today, sink);
    }

    private void emitExpired(List<SoilReportRef> reports, LocalDate today, Consumer<Alert> sink) {
        for (SoilReportRef report : reports) {
            if (expiryRule.isExpired(report.reportDate(), today)) {
                sink.accept(Alert.soilReportExpired(report, expiryRule.maxAgeMonths()));
            }
        }
    }
}
