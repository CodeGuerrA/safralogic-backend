package com.safralogic.backend.modules.ai.infrastructure.agent.tools.agronomy.embrapa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

import com.safralogic.backend.modules.ai.application.exception.AiIntegrationException;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa.respondeAgro.RespondeAgro;
import com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa.respondeAgro.RespondeAgroApiResult;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.KnowledgeSearchTally;

/** A busca anota no registro da consulta o que de fato aconteceu com a Embrapa, para o servidor decidir sem o modelo. */
class RespondeAgroApiToolsTest {

    private final RespondeAgro respondeAgro = mock(RespondeAgro.class);
    private final RespondeAgroApiTools tools = new RespondeAgroApiTools(respondeAgro, new ToolCallEventBus());
    private final KnowledgeSearchTally tally = new KnowledgeSearchTally();
    private final ToolContext context = new ToolContext(
            Map.of("requestId", "req-1", KnowledgeSearchTally.CONTEXT_KEY, tally));

    @Test
    void resultsFound_areRecordedAsFound() {
        when(respondeAgro.search(anyString(), anyInt())).thenReturn(List.of(new RespondeAgroApiResult(
                "O que é ferrugem?", "Doença fúngica.", "500 Perguntas Soja", "Doenças", 2010, null, "https://x/p.pdf")));

        String result = tools.searchAgroKnowledge("manejo de ferrugem asiática em soja", context);

        assertThat(result).contains("BOOK: 500 Perguntas Soja");
        assertThat(tally.anyFound()).isTrue();
        assertThat(tally.anyFailed()).isFalse();
    }

    @Test
    void embrapaFails_isRecordedAsFailedAndTheErrorStillReachesTheModel() {
        when(respondeAgro.search(anyString(), anyInt()))
                .thenThrow(new AiIntegrationException("Falha ao buscar na base RespondeAgro.", new RuntimeException()));

        assertThatThrownBy(() -> tools.searchAgroKnowledge("manejo de ferrugem asiática em soja", context))
                .isInstanceOf(AiIntegrationException.class);
        assertThat(tally.anyFailed()).isTrue();
        assertThat(tally.anyFound()).isFalse();
    }

    @Test
    void noResults_isNeitherFoundNorFailed() {
        when(respondeAgro.search(anyString(), anyInt())).thenReturn(List.of());

        assertThat(tools.searchAgroKnowledge("assunto sem dado", context)).startsWith("NO_RESULTS");
        assertThat(tally.anyFound()).isFalse();
        assertThat(tally.anyFailed()).isFalse();
    }
}
