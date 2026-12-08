package com.safralogic.backend.modules.ai.infrastructure.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.MemoryAdvisor;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.tool.annotation.Tool;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.safralogic.backend.modules.ai.infrastructure.agent.memory.ConversationMemoryAdvisors;
import com.safralogic.backend.modules.ai.infrastructure.agent.memory.ConversationSessionConfig;
import com.safralogic.backend.modules.ai.infrastructure.agent.privacy.DocumentMaskingFixtures;

/**
 * Reprodução do 400 da Anthropic "unexpected tool_use_id found in tool_result blocks": quando o modelo pede duas
 * ferramentas na mesma resposta em streaming, a volta seguinte precisa reenviar os dois {@code tool_use} junto dos
 * dois {@code tool_result}. Um servidor falso fala o protocolo de stream da Anthropic e guarda o que recebe.
 */
class ParallelToolCallStreamTest {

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
    void the_turn_after_two_parallel_tool_calls_sends_both_tool_uses_back() {
        script = List.of(finalText("Olá."), twoToolUses(), finalText("Pronto."));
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
        ChatClient agent = ChatClient.builder(model)
                .defaultTools(new Tools())
                .defaultAdvisors(ConversationMemoryAdvisors.create(sessionService, DocumentMaskingFixtures.advisor()))
                .build();

        ask(agent, "Oi");
        ask(agent, "Quais operações e fazendas?");

        assertThat(requests).hasSize(3);
        String afterTools = requests.get(2);
        JsonNode messages = JSON.readTree(afterTools).get("messages");
        JsonNode results = messages.get(messages.size() - 1);
        JsonNode calls = messages.get(messages.size() - 2);
        assertThat(blockIds(results, "tool_result", "tool_use_id")).containsExactly("toolu_A", "toolu_B");
        assertThat(calls.get("role").asString()).isEqualTo("assistant");
        assertThat(blockIds(calls, "tool_use", "id")).containsExactly("toolu_A", "toolu_B");
    }

    private static void ask(ChatClient agent, String question) {
        agent.prompt()
                .advisors(advisor -> advisor.param(MemoryAdvisor.CONVERSATION_ID, "user-1"))
                .user(question)
                .stream()
                .content()
                .collectList()
                .block();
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

    private static String twoToolUses() {
        return start()
                + event("content_block_start", "{\"type\":\"content_block_start\",\"index\":0,\"content_block\":{\"type\":\"text\",\"text\":\"\"}}")
                + event("content_block_delta", "{\"type\":\"content_block_delta\",\"index\":0,\"delta\":{\"type\":\"text_delta\",\"text\":\"Vou consultar.\"}}")
                + event("content_block_stop", "{\"type\":\"content_block_stop\",\"index\":0}")
                + toolUse(1, "toolu_A", "toolA")
                + toolUse(2, "toolu_B", "toolB")
                + event("message_delta", "{\"type\":\"message_delta\",\"delta\":{\"stop_reason\":\"tool_use\",\"stop_sequence\":null},\"usage\":{\"output_tokens\":30}}")
                + event("message_stop", "{\"type\":\"message_stop\"}");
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

    private static List<String> blockIds(JsonNode message, String type, String idField) {
        List<String> ids = new ArrayList<>();
        JsonNode content = message.get("content");
        if (content.isArray()) {
            content.forEach(block -> {
                if (type.equals(block.get("type").asString())) {
                    ids.add(block.get(idField).asString());
                }
            });
        }
        return ids;
    }
}
