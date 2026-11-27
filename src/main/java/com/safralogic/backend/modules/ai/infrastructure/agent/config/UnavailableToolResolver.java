package com.safralogic.backend.modules.ai.infrastructure.agent.config;

import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.resolution.ToolCallbackResolver;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.agent.tools.UnavailableToolCallback;

/**
 * Resolvedor do Spring AI para a ferramenta que o modelo pede e que não está na lista do especialista. Com a
 * propriedade {@code spring.ai.tools.resolution.fallback.enabled}, o Spring AI pergunta a ele em vez de parar a
 * resposta. Ele nunca devolve uma ferramenta de verdade, só o aviso: ligar o fallback não dá a nenhum especialista
 * acesso a ferramenta de outro (menor privilégio, AiConfigToolPrivilegeTest). Substitui o resolvedor padrão, que é
 * {@code @ConditionalOnMissingBean} no ToolCallingAutoConfiguration.
 */
@Component
public class UnavailableToolResolver implements ToolCallbackResolver {

    @Override
    public ToolCallback resolve(String toolName) {
        return new UnavailableToolCallback(toolName);
    }
}
