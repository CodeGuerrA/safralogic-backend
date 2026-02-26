package com.safralogic.backend.modules.ai.infrastructure.adapter.functions;

import java.util.function.Function;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Description;

import com.safralogic.backend.modules.ai.infrastructure.adapter.functions.dto.AgronomicExpertRequest;
import com.safralogic.backend.modules.ai.infrastructure.adapter.functions.dto.ReviewerRequest;
import com.safralogic.backend.modules.ai.infrastructure.adapter.workers.AgronomicExpertWorker;
import com.safralogic.backend.modules.ai.infrastructure.adapter.workers.ReviewerAgentWorker;

/**
 * Registra as "Tools" de roteamento para o Agente Supervisor.
 */
@Configuration
public class AgentRoutingFunctions {

    @Bean
    @Description("Aciona o engenheiro especialista agronômico. OBRIGATÓRIO utilizar esta ferramenta se o usuário pedir para calcular calagem, gessagem, recomendação de adubação, interpretação de solo matemáticas ou pesquisas em tabelas teóricas de livros.")
    public Function<AgronomicExpertRequest, String> callAgronomicExpert(AgronomicExpertWorker expertWorker) {
        return request -> expertWorker.executeExpertAnalysis(request.contextData());
    }

    @Bean
    @Description("Aciona o engenheiro revisor especialista. OBRIGATÓRIO chamar esta ferramenta APÓS ter obtido o resultado da análise do callAgronomicExpert, repassando o resultado bruto para o Revisor formatar e emitir o laudo final com referências.")
    public Function<ReviewerRequest, String> callReviewerAgent(ReviewerAgentWorker reviewerAgentWorker) {
        return request -> reviewerAgentWorker.reviewCalculation(request.calculationResultData());
    }
}
