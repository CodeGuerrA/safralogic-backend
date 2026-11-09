package com.safralogic.backend.modules.reports.infrastructure.listener;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.reports.domain.port.InterruptedReportPort;
import com.safralogic.backend.shared.util.BrazilDateTime;

/** No início do servidor, só o que está gerando há mais de 10 minutos é dado como interrompido. */
class InterruptedReportsRecoveryTest {

    @Test
    void onStartup_failsWhatIsGeneratingForMoreThanTenMinutes_inTheBrazilClock() {
        InterruptedReportPort port = mock(InterruptedReportPort.class);
        Clock clock = Clock.fixed(Instant.parse("2026-11-09T15:00:00Z"), BrazilDateTime.ZONE);

        new InterruptedReportsRecovery(port, clock).failInterruptedReports();

        // 15:00 UTC = 12:00 em São Paulo; o corte é 10 minutos antes, no mesmo fuso do created_at.
        verify(port).failGeneratingCreatedBefore(LocalDateTime.parse("2026-11-09T11:50:00"));
    }
}
