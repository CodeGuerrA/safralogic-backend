package com.safralogic.backend.modules.ai.infrastructure.agent.memory;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.MemoryAdvisor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.tool.annotation.Tool;

import com.safralogic.backend.modules.ai.application.port.ConversationLine;

import reactor.core.publisher.Flux;
import com.safralogic.backend.modules.ai.infrastructure.agent.privacy.DocumentMaskingFixtures;

/**
 * A resposta de uma ferramenta de resposta direta não passa pelo modelo, e a memória do Spring AI não a grava no
 * streaming: a conversa ficava com a pergunta sem resposta, e no turno seguinte o modelo refazia o pedido antigo
 * (visto com o modelo real em 25/11/2026: a calagem voltava quando se pedia a adubação). O texto que a pessoa viu
 * entra como fala do assistente; a resposta normal do modelo, que a memória já grava, não se repete.
 */
class DirectAnswerMemoryTest {

    private final SessionService sessions = DefaultSessionService.builder()
            .sessionRepository(new ConversationSessionConfig().conversationSessionRepository(Clock.systemUTC()))
            .build();
    private final SessionConversationMemoryAdapter notes = new SessionConversationMemoryAdapter(sessions);

    static final class Direct {

        @Tool(description = "calagem", returnDirect = true)
        String calculateLiming(String fieldName) {
            return "Calagem do " + fieldName;
        }
    }

    /** Com {@code direct}, o modelo só pede a ferramenta, para o talhão da última palavra; sem ele, responde com texto. */
    private record Model(boolean direct) implements ChatModel {

        @Override
        public ChatOptions getOptions() {
            return ToolCallingChatOptions.builder().build();
        }

        @Override
        public ChatResponse call(Prompt prompt) {
            throw new UnsupportedOperationException("o chat é em streaming");
        }

        @Override
        public Flux<ChatResponse> stream(Prompt prompt) {
            String question = prompt.getUserMessage().getText();
            String field = question.substring(question.lastIndexOf(' ') + 1);
            AssistantMessage reply = direct
                    ? AssistantMessage.builder().content("").toolCalls(List.of(new AssistantMessage.ToolCall("t1",
                            "function", "calculateLiming", "{\"fieldName\":\"" + field + "\"}"))).build()
                    : new AssistantMessage("Resposta do modelo");
            return Flux.just(new ChatResponse(List.of(new Generation(reply))));
        }
    }

    private void ask(boolean direct, String question) {
        Flux<String> answer = ChatClient.builder(new Model(direct))
                .defaultAdvisors(ConversationMemoryAdvisors.create(sessions, DocumentMaskingFixtures.advisor()))
                .defaultTools(new Direct())
                .build().prompt().user(question)
                .advisors(advisor -> advisor.param(MemoryAdvisor.CONVERSATION_ID, "u1"))
                .stream().content();
        notes.keepingDirectAnswer("u1", question, answer).collectList().block();
    }

    private List<String> log() {
        return sessions.getMessages("u1").stream().map(DirectAnswerMemoryTest::line).toList();
    }

    private static String line(Message message) {
        return message.getMessageType() + ": " + message.getText();
    }

    @Test
    void keepingDirectAnswer_directToolAnswer_isStoredAsTheAssistantReply() {
        ask(true, "calagem do T1");

        // a troca com a ferramenta fica no log (o advisor precisa dela) e a resposta mostrada entra depois
        assertThat(log()).containsExactly("USER: calagem do T1", "ASSISTANT: ", "TOOL: ",
                "ASSISTANT: \"Calagem do T1\"");
    }

    @Test
    void keepingDirectAnswer_modelTextAnswer_isNotStoredTwice() {
        ask(false, "oi");

        assertThat(log()).containsExactly("USER: oi", "ASSISTANT: Resposta do modelo");
    }

    @Test
    void keepingDirectAnswer_twoTurns_theSecondQuestionSeesTheFirstAnswered() {
        ask(true, "calagem do T1");
        ask(true, "calagem do T2");

        assertThat(log()).containsExactly("USER: calagem do T1", "ASSISTANT: ", "TOOL: ",
                "ASSISTANT: \"Calagem do T1\"", "USER: calagem do T2", "ASSISTANT: ", "TOOL: ",
                "ASSISTANT: \"Calagem do T2\"");
    }

    @Test
    void recentMessages_withToolExchangeInTheLog_returnsOnlyWhatWasSaid() {
        ask(true, "calagem do T1");

        assertThat(notes.recentMessages("u1", 10)).extracting(ConversationLine::text)
                .containsExactly("calagem do T1", "\"Calagem do T1\"");
    }
}
