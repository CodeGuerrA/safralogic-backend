package com.safralogic.backend.modules.ai.infrastructure.agent.tools.agronomy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.model.ToolContext;

import com.safralogic.backend.modules.ai.infrastructure.agent.worker.agronomy.embrapa.AgrofitWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.agronomy.embrapa.RespondeAgroWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.KnowledgeSearchTally;

import reactor.core.publisher.Flux;

/**
 * SEC-04: os subagentes recebem o usuário do token (ToolContext do servidor),
 * nunca o id da requisição, que é a chave da memória de conversa do usuário.
 */
@ExtendWith(MockitoExtension.class)
class SimpleAgroToolsTest {

    private static final String USER_ID = "kc-dono";
    private static final String REQUEST_ID = "req-1";

    @Mock
    private RespondeAgroWorker respondeAgroWorker;
    @Mock
    private AgrofitWorker agrofitWorker;
    @Spy
    private ToolCallEventBus toolCallEventBus = new ToolCallEventBus();

    @InjectMocks
    private SimpleAgroTools tools;

    private static ToolContext context() {
        return new ToolContext(ExtractUtils.toolContext(REQUEST_ID, USER_ID));
    }

    /** O registro das buscas é o da pergunta do orquestrador: é por ele que o orquestrador sabe se a Embrapa respondeu. */
    @Test
    void consultarEspecialistaManejo_passesTheQuestionTallyToTheSubAgent() {
        KnowledgeSearchTally tally = new KnowledgeSearchTally();
        Map<String, Object> withTally = new HashMap<>(ExtractUtils.toolContext(REQUEST_ID, USER_ID));
        withTally.put(KnowledgeSearchTally.CONTEXT_KEY, tally);
        when(respondeAgroWorker.queryAsSubAgent(anyString(), anyString(), anyString(), same(tally)))
                .thenReturn(Flux.just("ok"));

        assertThat(tools.consultarEspecialistaManejo("manejo de ferrugem em soja", new ToolContext(withTally)))
                .isEqualTo("ok");
    }

    @Test
    void consultarEspecialistaManejo_passesTheTokenUserAndTheRequestId() {
        when(respondeAgroWorker.queryAsSubAgent(anyString(), anyString(), anyString(), any(KnowledgeSearchTally.class)))
                .thenReturn(Flux.just("ok"));

        String result = tools.consultarEspecialistaManejo("manejo de ferrugem em soja", context());

        ArgumentCaptor<String> user = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> request = ArgumentCaptor.forClass(String.class);
        verify(respondeAgroWorker).queryAsSubAgent(anyString(), user.capture(), request.capture(),
                any(KnowledgeSearchTally.class));
        assertThat(user.getValue()).isEqualTo(USER_ID);
        assertThat(request.getValue()).isEqualTo(REQUEST_ID);
        assertThat(result).isEqualTo("ok");
    }

    @Test
    void consultarLegislacaoAgrofit_passesTheTokenUserAndTheRequestId() {
        when(agrofitWorker.queryAsSubAgent(anyString(), anyString(), anyString()))
                .thenReturn(Flux.just("ok"));

        String result = tools.consultarLegislacaoAgrofit("ferrugem asiática em soja", context());

        ArgumentCaptor<String> user = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> request = ArgumentCaptor.forClass(String.class);
        verify(agrofitWorker).queryAsSubAgent(anyString(), user.capture(), request.capture());
        assertThat(user.getValue()).isEqualTo(USER_ID);
        assertThat(request.getValue()).isEqualTo(REQUEST_ID);
        assertThat(result).isEqualTo("ok");
    }
}
