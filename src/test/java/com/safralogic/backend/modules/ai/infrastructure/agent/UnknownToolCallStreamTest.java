package com.safralogic.backend.modules.ai.infrastructure.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.client.advisor.api.MemoryAdvisor;
import org.springframework.ai.model.tool.DefaultToolCallingManager;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.tool.annotation.Tool;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.safralogic.backend.modules.ai.infrastructure.agent.memory.ConversationMemoryAdvisors;
import com.safralogic.backend.modules.ai.infrastructure.agent.memory.ConversationSessionConfig;
import com.safralogic.backend.modules.ai.infrastructure.agent.config.UnavailableToolResolver;
import com.safralogic.backend.modules.ai.infrastructure.agent.privacy.DocumentMaskingFixtures;

/**
 * Reprodução de 27/11 (13:20 UTC): o especialista de operações pediu {@code getFarms}, que não é dele, e o Spring AI
 * parou a resposta com "No ToolCallback found for tool name". Com o resolvedor do aviso e o fallback ligado, o modelo
 * recebe o aviso como resultado e a resposta segue. Um servidor falso fala o protocolo de stream da Anthropic.
 */
class UnknownToolCallStreamTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private HttpServer server;
    private final List<String> requests = new CopyOnWriteArrayList<>();
    private List<String> script = List.of();

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/messages", this::answer);
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void stream_modelCallsAToolTheAgentDoesNotHave_getsTheNoticeAndTheAnswerGoesOn() {
        script = List.of(oneToolUse("toolu_X", "getFarms"), finalText("Sua agenda."));
        AnthropicChatModel model = AnthropicChatModel.builder()
                .options(AnthropicChatOptions.builder()
                        .apiKey("test-key")
                        .baseUrl("http://127.0.0.1:" + server.getAddress().getPort())
                        .model("claude-test")
                        .maxTokens(256)
                        .maxRetries(0)
                        .build())
                .build();
        ConversationSessionConfig sessions = new ConversationSessionConfig();
        SessionService sessionService = sessions.conversationSessionService(
                sessions.conversationSessionRepository(Clock.systemUTC()));
        // Como a autoconfiguração faz: o laço das ferramentas roda no ToolCallingAdvisor do ChatClient, com o gerenciador
        // que usa o resolvedor e a propriedade spring.ai.tools.resolution.fallback.enabled.
        ToolCallingAdvisor.Builder<?> toolLoop = ToolCallingAdvisor.builder()
                .toolCallingManager(DefaultToolCallingManager.builder()
                        .toolCallbackResolver(new UnavailableToolResolver())
                        .resolutionFallbackEnabled(true)
                        .build());
        ChatClient agent = ChatClient.builder(model, ObservationRegistry.NOOP, null, null, toolLoop)
                .defaultTools(new Tools())
                .defaultAdvisors(ConversationMemoryAdvisors.create(sessionService, DocumentMaskingFixtures.advisor()))
                .build();

        List<String> answer = agent.prompt()
                .advisors(advisor -> advisor.param(MemoryAdvisor.CONVERSATION_ID, "user-1"))
                .user("Quais operações?")
                .stream()
                .content()
                .collectList()
                .block();

        assertThat(String.join("", answer)).contains("Sua agenda.");
        JsonNode messages = JSON.readTree(requests.get(1)).get("messages");
        JsonNode result = messages.get(messages.size() - 1).get("content").get(0);
        assertThat(result.get("tool_use_id").asString()).isEqualTo("toolu_X");
        assertThat(result.toString()).contains("não é deste especialista");
    }

    private static String oneToolUse(String id, String name) {
        return start()
                + toolUse(0, id, name)
                + event("message_delta", "{\"type\":\"message_delta\",\"delta\":{\"stop_reason\":\"tool_use\",\"stop_sequence\":null},\"usage\":{\"output_tokens\":30}}")
                + event("message_stop", "{\"type\":\"message_stop\"}");
    }

    static class Tools {
        @Tool(description = "toolA")
        String toolA(String q) {
            return "toolA ok";
        }

        @Tool(description = "toolB")
        String toolB(String q) {
            return "toolB ok";
        }
    }

    private void answer(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        requests.add(body);
        String stream = script.get(requests.size() - 1);
        exchange.getResponseHeaders().add("Content-Type", "text/event-stream");
        exchange.sendResponseHeaders(200, 0);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(stream.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static String finalText(String text) {
        return start()
                + event("content_block_start", "{\"type\":\"content_block_start\",\"index\":0,\"content_block\":{\"type\":\"text\",\"text\":\"\"}}")
                + event("content_block_delta", "{\"type\":\"content_block_delta\",\"index\":0,\"delta\":{\"type\":\"text_delta\",\"text\":\"" + text + "\"}}")
                + event("content_block_stop", "{\"type\":\"content_block_stop\",\"index\":0}")
                + event("message_delta", "{\"type\":\"message_delta\",\"delta\":{\"stop_reason\":\"end_turn\",\"stop_sequence\":null},\"usage\":{\"output_tokens\":3}}")
                + event("message_stop", "{\"type\":\"message_stop\"}");
    }

    private static String start() {
        return event("message_start", "{\"type\":\"message_start\",\"message\":{\"id\":\"msg_1\",\"type\":\"message\",\"role\":\"assistant\","
                + "\"model\":\"claude-test\",\"content\":[],\"stop_reason\":null,\"stop_sequence\":null,"
                + "\"usage\":{\"input_tokens\":10,\"output_tokens\":1}}}");
    }

    private static String toolUse(int index, String id, String name) {
        return event("content_block_start", "{\"type\":\"content_block_start\",\"index\":" + index
                + ",\"content_block\":{\"type\":\"tool_use\",\"id\":\"" + id + "\",\"name\":\"" + name + "\",\"input\":{}}}")
                + event("content_block_delta", "{\"type\":\"content_block_delta\",\"index\":" + index
                        + ",\"delta\":{\"type\":\"input_json_delta\",\"partial_json\":\"{\\\"q\\\":\\\"x\\\"}\"}}")
                + event("content_block_stop", "{\"type\":\"content_block_stop\",\"index\":" + index + "}");
    }

    private static String event(String name, String data) {
        return "event: " + name + "\ndata: " + data + "\n\n";
    }
}
