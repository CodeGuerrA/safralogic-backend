package com.safralogic.backend.modules.ai.infrastructure.agent.worker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.session.CreateSessionRequest;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.chat.messages.UserMessage;

import com.safralogic.backend.modules.ai.application.task.CollectedItem;
import com.safralogic.backend.modules.ai.application.task.SuspendedTask;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;
import com.safralogic.backend.modules.ai.infrastructure.agent.memory.SessionConversationMemoryAdapter;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.core.TaskSnapshotWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.core.TaskSnapshotWorker.TaskSnapshot;

class TaskSnapshotWorkerTest {

    private final ChatClient agent = mock(ChatClient.class, Mockito.RETURNS_DEEP_STUBS);
    private final SessionService sessions = DefaultSessionService.builder()
            .sessionRepository(InMemorySessionRepository.builder().build()).build();
    private final SessionConversationMemoryAdapter memory = new SessionConversationMemoryAdapter(sessions);
    private final TaskSnapshotWorker worker = new TaskSnapshotWorker(agent, memory);

    /** Grava na sessão como o advisor de memória grava: o log recebe a pergunta e a resposta, na ordem. */
    private void saveAll(List<Message> messages) {
        sessions.findOrCreate(CreateSessionRequest.builder().id("u1").build());
        messages.forEach(message -> sessions.appendMessage("u1", message));
    }

    private void remember(String text) {
        saveAll(List.of(new UserMessage(text), new AssistantMessage("Qual a área?")));
    }

    private void modelReturns(TaskSnapshot snapshot) {
        when(agent.prompt().user(Mockito.<String>any()).call().entity(eq(TaskSnapshot.class)))
                .thenReturn(snapshot);
    }

    private SuspendedTask run() {
        return worker.snapshot("u1", FlowState.FIELD_ACTIVE, RouteDecision.FIELD).block();
    }

    @Test
    void snapshot_pendingModelAnswer_becomesATask() {
        remember("cadastrar talhão Boa Vista");
        modelReturns(new TaskSnapshot(true, "cadastro do talhão Boa Vista",
                List.of(new CollectedItem("Fazenda", "Esperança")), List.of("Área")));

        assertThat(run()).isEqualTo(new SuspendedTask(FlowState.FIELD_ACTIVE, RouteDecision.FIELD,
                "cadastro do talhão Boa Vista", List.of(new CollectedItem("Fazenda", "Esperança")),
                List.of("Área")));
    }

    @Test
    void snapshot_blankEntries_areDroppedBeforeBuildingTheTask() {
        remember("cadastrar talhão");
        modelReturns(new TaskSnapshot(true, "cadastro do talhão", Arrays.asList(
                new CollectedItem("Fazenda", "Esperança"), new CollectedItem(" ", "x"),
                new CollectedItem("Cultura", null), new CollectedItem("Solo", "  "), null),
                List.of("Área", "  ", "")));

        assertThat(run()).isEqualTo(new SuspendedTask(FlowState.FIELD_ACTIVE, RouteDecision.FIELD,
                "cadastro do talhão", List.of(new CollectedItem("Fazenda", "Esperança")), List.of("Área")));
    }

    @Test
    void snapshot_onlyBlankMissing_isEmpty() {
        remember("oi");
        modelReturns(new TaskSnapshot(true, "cadastro", List.of(), List.of(" ", "")));

        assertThat(run()).isNull();
    }

    @Test
    void snapshot_notPending_isEmpty() {
        remember("oi");
        modelReturns(new TaskSnapshot(false, "cadastro", List.of(), List.of("Área")));

        assertThat(run()).isNull();
    }

    @Test
    void snapshot_blankTitle_isEmpty() {
        remember("oi");
        modelReturns(new TaskSnapshot(true, "  ", List.of(), List.of("Área")));

        assertThat(run()).isNull();
    }

    @Test
    void snapshot_emptyMissing_isEmpty() {
        remember("oi");
        modelReturns(new TaskSnapshot(true, "cadastro", List.of(), List.of()));

        assertThat(run()).isNull();
    }

    @Test
    void snapshot_nullCollected_isEmpty() {
        remember("oi");
        modelReturns(new TaskSnapshot(true, "cadastro", null, List.of("Área")));

        assertThat(run()).isNull();
    }

    @Test
    void snapshot_modelError_isEmpty() {
        remember("oi");
        when(agent.prompt().user(Mockito.<String>any()).call().entity(eq(TaskSnapshot.class)))
                .thenThrow(new RuntimeException("boom"));

        assertThat(run()).isNull();
    }

    @Test
    void snapshot_emptyMemory_skipsTheModel() {
        assertThat(run()).isNull();

        verify(agent, never()).prompt();
    }

    @Test
    void snapshot_longConversation_sendsOnlyTheLast12Messages() {
        List<Message> messages = new ArrayList<>();
        for (int i = 1; i <= 20; i++) {
            messages.add(i % 2 == 1 ? new UserMessage("msg-" + i + "-fim") : new AssistantMessage("msg-" + i + "-fim"));
        }
        saveAll(messages);
        modelReturns(new TaskSnapshot(false, "", List.of(), List.of()));
        ArgumentCaptor<String> sent = ArgumentCaptor.forClass(String.class);

        run();

        verify(agent.prompt(), atLeastOnce()).user(sent.capture());
        assertThat(sent.getAllValues().getLast()).doesNotContain("msg-8-fim").contains("msg-9-fim", "msg-20-fim");
        assertThat(sent.getAllValues().getLast()).contains("Pessoa: msg-9-fim").contains("Assistente: msg-20-fim");
        assertThat(sent.getAllValues().getLast()).startsWith("<conversation>\n").endsWith("</conversation>");
    }

    @Test
    void snapshot_afterResume_sendsTheResumeNoteFromMemory() {
        // A retomada grava o retrato como nota do assistente; um novo desvio tem de ler o que já fora informado.
        saveAll(List.of(
                new AssistantMessage("Resuming.\n<suspended_task>\nAlready provided:\n- Fazenda: Esperança\n</suspended_task>"),
                new UserMessage("Retomar a tarefa em espera."),
                new AssistantMessage("Falta a área.")));
        modelReturns(new TaskSnapshot(false, "", List.of(), List.of()));
        ArgumentCaptor<String> sent = ArgumentCaptor.forClass(String.class);

        run();

        verify(agent.prompt(), atLeastOnce()).user(sent.capture());
        assertThat(sent.getAllValues().getLast()).contains("Assistente: Resuming.", "- Fazenda: Esperança");
    }

    /** O print de 07/12: "Falta: Mês" com a data 09/12 já informada. */
    @Test
    void snapshot_missingOnlyAPartOfAnInformedDate_isEmpty() {
        remember("posso pulverizar o talhão 01 dia 09/12?");
        modelReturns(new TaskSnapshot(true, "verificação de risco de pulverização no talhão 01",
                List.of(new CollectedItem("Talhão", "Talhão 01"), new CollectedItem("Data", "09/12")),
                List.of("Mês")));

        assertThat(run()).isNull();
    }

    @Test
    void snapshot_missingWhatIsAlreadyInformed_dropsIt_andKeepsWhatReallyMisses() {
        remember("cadastrar talhão Boa Vista");
        modelReturns(new TaskSnapshot(true, "cadastro do talhão Boa Vista",
                List.of(new CollectedItem("Fazenda", "Esperança")), List.of("fazenda", "Área")));

        assertThat(run().missing()).containsExactly("Área");
    }
}
