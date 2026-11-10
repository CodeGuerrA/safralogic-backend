package com.safralogic.backend.modules.reports.infrastructure.listener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import com.safralogic.backend.modules.reports.domain.port.InterruptedReportPort;
import com.safralogic.backend.modules.reports.infrastructure.config.ReportAsyncConfig;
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

    /**
     * O limite de 3 relatórios em geração por pessoa trava o pedido seguinte: um pedido preso depois do
     * início do servidor não pode esperar o próximo reinício. A varredura repete a cada poucos minutos.
     */
    @Test
    void recovery_alsoRunsOnASchedule_notOnlyAtStartup() throws Exception {
        Scheduled scheduled = InterruptedReportsRecovery.class.getMethod("failInterruptedReports")
                .getAnnotation(Scheduled.class);

        assertThat(scheduled).isNotNull();
        assertThat(scheduled.fixedDelay()).isBetween(60_000L, 600_000L);
        assertThat(AnnotatedElementUtils.hasAnnotation(ReportAsyncConfig.class, EnableScheduling.class)).isTrue();
    }
}
