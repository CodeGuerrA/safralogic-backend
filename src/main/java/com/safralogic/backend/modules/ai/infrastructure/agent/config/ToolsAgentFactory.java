package com.safralogic.backend.modules.ai.infrastructure.agent.config;

import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.session.SessionService;

import com.safralogic.backend.modules.ai.infrastructure.agent.memory.ConversationMemoryAdvisors;
import com.safralogic.backend.modules.ai.infrastructure.agent.privacy.DocumentMaskingAdvisor;

/**
 * Monta o agente de ferramentas do chat: o mesmo sistema, modelo e memória, só com as ferramentas do worker
 * (menor privilégio, OWASP LLM01/LLM06). Fica fora do {@link AiConfig} para que um especialista novo monte o
 * agente na própria configuração.
 */
public final class ToolsAgentFactory {

    private ToolsAgentFactory() {
    }

    public static ChatClient create(ChatClient.Builder builder, Object tools, SessionService sessionService,
            DocumentMaskingAdvisor documentMasking) {
        return createWith(builder, sessionService, documentMasking, tools);
    }

    /** O agente de um especialista que reúne ferramentas de mais de uma classe (cada classe, um assunto). */
    public static ChatClient createWith(ChatClient.Builder builder, SessionService sessionService,
            DocumentMaskingAdvisor documentMasking, Object... tools) {
        return builder
                .defaultSystem(
                        """
                                You are a Safralogic assistant specializing in agricultural management.

                                You can:
                                - Propose registering or editing producers, farms and fields (the user confirms in the chat; nothing is saved before that).
                                - List all registered producers of the authenticated user.
                                - List all farms (fazendas) of the authenticated user (use getFarms).
                                - Create farms for existing producers (you can search for the producer by name directly in the farm creation tool).
                                - Create fields/talhoes for existing farms (you can search for the farm by name directly in the field creation tool).
                                - List fields of a farm by the farm name (use listFields).
                                - List operations of a specific field by its name (use listOperationsByFieldName).
                                - List soil analyses for a specific field (use listSoilAnalysesByField).
                                - Extract and display data from a stored soil analysis (use extractSoilAnalysisData).

                                Whenever the user asks about operations of a specific field, use the listOperationsByFieldName tool.
                                If the user did not say which field, call the field tool WITHOUT the field name: it shows the user's fields as buttons. NEVER ask in text which field.
                                The authenticated user is resolved by the server on every tool call; NEVER ask for or accept a user ID.
                                Always respond to the user in Portuguese (pt-BR).
                            """)
                .defaultOptions(AnthropicChatOptions.builder()
                        .model("claude-sonnet-4-6")
                        .maxTokens(4096))
                .defaultTools(tools)
                .defaultAdvisors(ConversationMemoryAdvisors.create(sessionService, documentMasking))
                .build();
    }
}
