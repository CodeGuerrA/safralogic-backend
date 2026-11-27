package com.safralogic.backend.modules.ai.infrastructure.agent.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ai.tool.ToolCallback;

import com.safralogic.backend.modules.ai.infrastructure.agent.tools.UnavailableToolCallback;

/**
 * Menor privilégio com o fallback de resolução ligado: o resolvedor nunca entrega uma ferramenta de verdade, só o
 * aviso. Um especialista que pede a consulta de outro recebe o aviso e segue com as próprias ferramentas.
 */
class UnavailableToolResolverTest {

    private final UnavailableToolResolver resolver = new UnavailableToolResolver();

    @ParameterizedTest
    @ValueSource(strings = {"getFarms", "createFarm", "rescheduleOperation", "qualquerNome"})
    void resolve_anyToolName_returnsOnlyTheNoticeUnderThatName(String name) {
        ToolCallback callback = resolver.resolve(name);

        assertThat(callback).isInstanceOf(UnavailableToolCallback.class);
        assertThat(callback.getToolDefinition().name()).isEqualTo(name);
        assertThat(callback.call("{\"farmName\":\"Boa Vista\"}")).isEqualTo(UnavailableToolCallback.NOTICE);
    }
}
