package com.safralogic.backend.modules.ai.infrastructure.agent.worker.reports;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;

import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;

/** O modelo é um dublê: nenhuma chamada paga. Confere só o que o pedido diz ao modelo. */
class ReportWorkerPromptTest {

    private final ChatClient chatClient = mock(ChatClient.class, RETURNS_DEEP_STUBS);
    private final ReportWorker worker = new ReportWorker(chatClient);

    private String promptFor(GenerateReportDomainRequest request) {
        ChatClient.ChatClientRequestSpec spec = chatClient.prompt();
        worker.synthesize(request, "user-1");
        ArgumentCaptor<String> message = ArgumentCaptor.forClass(String.class);
        verify(spec).user(message.capture());
        return message.getValue();
    }

    @Test
    void requestedPeriod_isPassedToTheModel() {
        GenerateReportDomainRequest request = GenerateReportDomainRequest.builder().farmId(1L).fieldIds(List.of(10L)).cycleId(5L)
                .type(ReportType.VISIT).periodStart(LocalDate.of(2026, 9, 1)).periodEnd(LocalDate.of(2026, 9, 30))
                .useAi(true).build();

        assertThat(promptFor(request)).contains("01/09/2026").contains("30/09/2026");
    }

    @Test
    void noPeriod_addsNothingAboutDates() {
        GenerateReportDomainRequest request = GenerateReportDomainRequest.builder().farmId(1L).fieldIds(List.of(10L)).cycleId(5L)
                .type(ReportType.VISIT).useAi(true).build();

        assertThat(promptFor(request)).doesNotContain("período");
    }
}
