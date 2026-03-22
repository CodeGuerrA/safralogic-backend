package com.safralogic.backend.modules.ai.infrastructure.adapter.builder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.quality.Strictness;
import org.mockito.junit.jupiter.MockitoSettings;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.tool.ToolCallback;

import com.safralogic.backend.modules.ai.infrastructure.adapter.strategy.AgentRole;
import com.safralogic.backend.modules.ai.infrastructure.adapter.strategy.AiModelStrategy;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AgentBuilderTest {

    @Mock
    private ChatClient.Builder clientBuilder;

    @Mock
    private ChatClient chatClient;

    @Mock
    private ToolCallback toolCallback;

    @Mock
    private AiModelStrategy modelStrategy;

    @BeforeEach
    void setUp() {
        when(clientBuilder.defaultSystem(anyString())).thenReturn(clientBuilder);
        when(clientBuilder.defaultOptions(any())).thenReturn(clientBuilder);
        when(clientBuilder.defaultTools(anyList())).thenReturn(clientBuilder);
        when(clientBuilder.defaultTools(any(String[].class))).thenReturn(clientBuilder);
        when(clientBuilder.build()).thenReturn(chatClient);
    }

    @Test
    @DisplayName("Deve construir ChatClient com system prompt configurado")
    void should_build_chatclient_with_system_prompt() {
        ChatClient result = new AgentBuilder(clientBuilder)
                .systemPrompt("meu system prompt")
                .model("gpt-4o")
                .build();

        verify(clientBuilder).defaultSystem("meu system prompt");
        verify(clientBuilder).build();
        assertNotNull(result);
    }

    @Test
    @DisplayName("Deve registrar ferramentas quando lista não está vazia")
    void should_register_tools_when_list_is_not_empty() {
        new AgentBuilder(clientBuilder)
                .model("gpt-4o")
                .tools(List.of(toolCallback))
                .build();

        verify(clientBuilder).defaultTools(List.of(toolCallback));
    }

    @Test
    @DisplayName("Não deve registrar ferramentas quando lista está vazia")
    void should_not_register_tools_when_list_is_empty() {
        new AgentBuilder(clientBuilder)
                .model("gpt-4o")
                .tools(List.of())
                .build();

        verify(clientBuilder, never()).defaultTools(anyList());
    }

    @Test
    @DisplayName("Deve registrar function names quando fornecidos")
    void should_register_function_names_when_provided() {
        new AgentBuilder(clientBuilder)
                .model("gpt-4o")
                .functionNames("callExpert", "callReviewer")
                .build();

        verify(clientBuilder).defaultTools("callExpert", "callReviewer");
    }

    @Test
    @DisplayName("Não deve registrar function names quando array vazio")
    void should_not_register_function_names_when_array_is_empty() {
        new AgentBuilder(clientBuilder)
                .model("gpt-4o")
                .build();

        verify(clientBuilder, never()).defaultTools(any(String[].class));
    }

    @Test
    @DisplayName("Deve usar modelo resolvido pela strategy quando strategy e role configurados")
    void should_use_strategy_model_when_strategy_and_role_set() {
        when(modelStrategy.resolveModel(AgentRole.EXPERT)).thenReturn("gpt-4o");

        new AgentBuilder(clientBuilder)
                .strategy(modelStrategy)
                .role(AgentRole.EXPERT)
                .build();

        verify(modelStrategy).resolveModel(AgentRole.EXPERT);
        verify(clientBuilder).defaultOptions(any());
    }

    @Test
    @DisplayName("Deve usar model() quando strategy não configurada")
    void should_use_explicit_model_when_no_strategy() {
        new AgentBuilder(clientBuilder)
                .model("gpt-4o-mini")
                .build();

        verify(clientBuilder).defaultOptions(any());
        verifyNoInteractions(modelStrategy);
    }
}
