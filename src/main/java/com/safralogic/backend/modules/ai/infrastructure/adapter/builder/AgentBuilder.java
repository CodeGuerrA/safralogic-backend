package com.safralogic.backend.modules.ai.infrastructure.adapter.builder;

import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.tool.ToolCallback;

import com.safralogic.backend.modules.ai.infrastructure.adapter.strategy.AgentRole;
import com.safralogic.backend.modules.ai.infrastructure.adapter.strategy.AiModelStrategy;

/**
 * Builder fluente para criação de ChatClient para agentes SafraLogic.
 * Centraliza defaults (temperature=0.0, OpenAiChatOptions) e elimina
 * boilerplate repetido nos workers.
 */
public class AgentBuilder {

    private final ChatClient.Builder clientBuilder;
    private String systemPrompt = "";
    private String model;
    private double temperature = 0.0;
    private AiModelStrategy modelStrategy;
    private AgentRole role;
    private List<ToolCallback> tools = new ArrayList<>();
    private String[] functionNames = new String[0];

    public AgentBuilder(ChatClient.Builder clientBuilder) {
        this.clientBuilder = clientBuilder;
    }

    public AgentBuilder systemPrompt(String prompt) {
        this.systemPrompt = prompt;
        return this;
    }

    public AgentBuilder model(String model) {
        this.model = model;
        return this;
    }

    public AgentBuilder temperature(double temperature) {
        this.temperature = temperature;
        return this;
    }

    public AgentBuilder strategy(AiModelStrategy strategy) {
        this.modelStrategy = strategy;
        return this;
    }

    public AgentBuilder role(AgentRole role) {
        this.role = role;
        return this;
    }

    public AgentBuilder tools(List<ToolCallback> tools) {
        this.tools = new ArrayList<>(tools);
        return this;
    }

    public AgentBuilder functionNames(String... names) {
        this.functionNames = names;
        return this;
    }

    public ChatClient build() {
        String resolvedModel = (modelStrategy != null && role != null)
                ? modelStrategy.resolveModel(role)
                : model;

        ChatClient.Builder configured = clientBuilder
                .defaultSystem(systemPrompt)
                .defaultOptions(OpenAiChatOptions.builder()
                        .model(resolvedModel)
                        .temperature(temperature)
                        .build());

        if (!tools.isEmpty()) {
            configured = configured.defaultTools(tools);
        }
        if (functionNames.length > 0) {
            configured = configured.defaultTools(functionNames);
        }

        return configured.build();
    }
}
