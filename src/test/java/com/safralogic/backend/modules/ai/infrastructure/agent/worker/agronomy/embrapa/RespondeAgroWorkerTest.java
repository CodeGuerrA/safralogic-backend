package com.safralogic.backend.modules.ai.infrastructure.agent.worker.agronomy.embrapa;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;

import com.safralogic.backend.modules.ai.infrastructure.agent.support.KnowledgeSearchTally;

import reactor.core.publisher.Flux;

/**
 * O relatório de manejo só sai com o nome da Embrapa se alguma busca leu dado da base. No caso real (18/11/2026), a
 * Embrapa fechou a conexão, a ferramenta falhou e o modelo escreveu o diagnóstico de memória, com o título "Embrapa".
 */
class RespondeAgroWorkerTest {

    private static final String MEMORY_REPORT = "## Diagnóstico e Identificação\nFerrugem-asiática…";

    @Test
    void searchFoundData_reportGoesThrough() {
        KnowledgeSearchTally tally = new KnowledgeSearchTally();
        tally.recordFailed();
        tally.recordFound();

        assertThat(RespondeAgroWorker.reportOrMarker(tally, MEMORY_REPORT)).isEqualTo(MEMORY_REPORT);
    }

    @Test
    void searchFailedAndNothingRead_becomesTheUnavailableMarker() {
        KnowledgeSearchTally tally = new KnowledgeSearchTally();
        tally.recordFailed();

        assertThat(RespondeAgroWorker.reportOrMarker(tally, MEMORY_REPORT))
                .isEqualTo(RespondeAgroWorker.EMBRAPA_UNAVAILABLE);
    }

    @Test
    void searchEmptyOrNeverCalled_becomesNoResults() {
        assertThat(RespondeAgroWorker.reportOrMarker(new KnowledgeSearchTally(), MEMORY_REPORT))
                .isEqualTo(RespondeAgroWorker.NO_RESULTS);
    }

    /** Dublê do modelo que responde sem chamar a busca, como faz quando ignora a regra: o servidor não deixa passar. */
    @Test
    void modelWritesAReportWithoutSearching_theWorkerReturnsNoResults() {
        ChatModel answersFromMemory = new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                throw new UnsupportedOperationException("o subagente usa stream");
            }

            @Override
            public ChatOptions getDefaultOptions() {
                return ToolCallingChatOptions.builder().build();
            }

            @Override
            public Flux<ChatResponse> stream(Prompt prompt) {
                return Flux.just("## Diagnóstico ", "e Identificação")
                        .map(c -> new ChatResponse(List.of(new Generation(new AssistantMessage(c)))));
            }
        };

        List<String> out = new RespondeAgroWorker(ChatClient.create(answersFromMemory))
                .queryAsSubAgent("manchas alaranjadas nas folhas de soja", "u1", "req-1", new KnowledgeSearchTally())
                .collectList().block();

        assertThat(out).containsExactly(RespondeAgroWorker.NO_RESULTS);
    }
}
