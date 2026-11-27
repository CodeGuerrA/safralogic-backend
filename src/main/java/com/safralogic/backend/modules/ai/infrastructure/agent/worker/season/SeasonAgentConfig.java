package com.safralogic.backend.modules.ai.infrastructure.agent.worker.season;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.session.SessionService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.ai.infrastructure.agent.config.ToolsAgentFactory;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.season.SeasonLaunchTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.season.SeasonTools;

/**
 * A montagem do especialista de safra, fora do {@code AiConfig}: a leitura do resultado e as duas propostas
 * (iniciar a safra e lançar a colheita), gravadas só no Confirmar.
 */
@Configuration
public class SeasonAgentConfig {

    @Bean
    public ChatClient seasonAgent(ChatClient.Builder builder, SeasonTools seasonTools, SeasonLaunchTools launchTools,
            SessionService sessionService) {
        return ToolsAgentFactory.createWith(builder, sessionService, seasonTools, launchTools);
    }
}
