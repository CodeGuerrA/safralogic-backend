package com.safralogic.backend.modules.ai.infrastructure.agent.worker.visit;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.session.SessionService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.ai.infrastructure.agent.config.ToolsAgentFactory;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.visit.VisitFinalizeTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.visit.VisitTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.privacy.DocumentMaskingAdvisor;

/**
 * A montagem do especialista de visitas, fora do {@code AiConfig}: um assunto novo ou uma ferramenta nova dele
 * muda este arquivo, não o núcleo. Só propõem (agendar, corrigir, finalizar); nada grava sem o Confirmar.
 */
@Configuration
public class VisitAgentConfig {

    @Bean
    public ChatClient visitAgent(ChatClient.Builder builder, VisitTools visitTools, VisitFinalizeTools finalizeTools,
            SessionService sessionService, DocumentMaskingAdvisor documentMasking) {
        return ToolsAgentFactory.createWith(builder, sessionService, documentMasking, visitTools, finalizeTools);
    }
}
