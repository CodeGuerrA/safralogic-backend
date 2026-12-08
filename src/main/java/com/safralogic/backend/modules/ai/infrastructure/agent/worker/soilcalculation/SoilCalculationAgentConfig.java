package com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation;

import java.util.List;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.session.SessionService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.ai.application.worker.core.HelpEntry;
import com.safralogic.backend.modules.ai.application.worker.core.RouteGuide;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;
import com.safralogic.backend.modules.ai.infrastructure.agent.config.ToolsAgentFactory;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.agronomy.PlantingWindowTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.agronomy.SoilCalculationHistoryTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.agronomy.SoilCalculationTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.privacy.DocumentMaskingAdvisor;

/**
 * Tudo o que o especialista de cálculo de solo traz para a aplicação, sem tocar no {@code AiConfig}: o agente com
 * as ferramentas dele e o trecho dele no prompt do roteador.
 */
@Configuration
public class SoilCalculationAgentConfig {

    @Bean
    public RouteGuide soilCalculationRouteGuide() {
        return new RouteGuide(RouteDecision.SOIL_CALCULATION,
                """
                - SOIL_CALCULATION: user asks the assistant to INTERPRET or CALCULATE from the soil analysis already stored for a field (talhão): how fertile it is ("interprete a análise do talhão 1", "como está a fertilidade do talhão 3"), liming ("quanto calcário o talhão 2 precisa", "calagem do talhão 2"), gypsum ("preciso de gesso no talhão 2"), fertilization for an expected yield ("adubação para 60 sacas por hectare no talhão 1"), whether a planting date fits the ZARC ("posso plantar soja dia 10/10 no talhão 1"), or when planting is indicated, the whole ZARC window ("quando posso plantar soja no talhão 1", "janela de plantio do talhão 2"), or what was already calculated for a field ("o que já calculei no talhão 1", "histórico de cálculos do talhão 2"). The numbers come from the server, never typed by the user.
                  BOUNDARIES of SOIL_CALCULATION:
                  - Only listing or reading the stored analyses is SOIL_ANALYSIS, not a calculation: "extraia a análise 2" or "quais análises o talhão 1 tem" is SOIL_ANALYSIS, while "interprete a análise do talhão 1" is SOIL_CALCULATION.
                  - Choosing the report (laudo), the layer or the method of a calculation is SOIL_CALCULATION, even when the message names a report or an analysis: "calcule a gessagem com o laudo-real-laboratorio.pdf" or "use o laudo 3 na calagem" is SOIL_CALCULATION, and so is a short choice ("pode ser o 3", "o segundo") during a calculation; only listing or extracting the analyses, with no calculation asked, is SOIL_ANALYSIS.
                  - An expected yield for fertilization is not a season result: "adubação para 60 sacas por hectare no talhão 1" is SOIL_CALCULATION, while "quanto produzi no talhão 1" or "deu lucro na safra do talhão 1" is SEASON_RESULT.
                  - Asking HOW MUCH or WHETHER is a calculation, scheduling the work is an operation: "quanto calcário aplicar no talhão 2" is SOIL_CALCULATION, while "agende a calagem do talhão 2 para sexta" is OPERATION; "posso plantar dia 10/10 no talhão 1" is SOIL_CALCULATION, while "agende o plantio para 10/10" is OPERATION.
                  - A general question without a field is not a calculation: "o que é calagem" or "qual a melhor época de plantar soja" is SIMPLE_AGRO.""",
                true, List.of("Current Flow SOIL_CALCULATION_ACTIVE + \"agende a calagem para amanhã\" -> OPERATION", "Current Flow OPERATION_ACTIVE + \"quanto calcário o talhão 2 precisa?\" -> SOIL_CALCULATION", "Current Flow SOIL_ANALYSIS_ACTIVE + \"calcule a gessagem com esse laudo\" -> SOIL_CALCULATION"),
                List.of(
                        new HelpEntry("Interpretação do solo",
                                "A classe (baixa, média, alta) de cada atributo do laudo, pelo manual da região da fazenda",
                                "Interprete a análise do Talhão Norte",
                                List.of("SoilCalculationTools.interpretSoilLayer")),
                        new HelpEntry("Adubação",
                                "As doses de nitrogênio, fósforo e potássio em kg/ha para a produtividade esperada",
                                "Adubação para 60 sacas por hectare no Talhão Norte",
                                List.of("SoilCalculationTools.recommendFertilization")),
                        new HelpEntry("Calagem",
                                "A dose de calcário em t/ha e o total do talhão, pelo método da região da fazenda (saturação por bases, índice SMP ou neutralização do alumínio)",
                                "Quanto de calcário no Talhão Norte?",
                                List.of("SoilCalculationTools.calculateLiming")),
                        new HelpEntry("Gessagem",
                                "Se o gesso é indicado e a dose em kg/ha, pela camada de 20 a 40 cm",
                                "Preciso de gesso no Talhão Norte?",
                                List.of("SoilCalculationTools.calculateGypsum")),
                        new HelpEntry("Data de plantio",
                                "Se uma data está dentro da janela do ZARC no talhão",
                                "Posso plantar soja dia 10/10 no Talhão Norte?",
                                List.of("SoilCalculationTools.evaluatePlantingDate")),
                        new HelpEntry("Janela de plantio",
                                "Os períodos do ano em que o ZARC indica plantio no talhão e o risco de perda de cada um, por grupo de cultivar",
                                "Quando posso plantar soja no Talhão Norte?",
                                List.of("PlantingWindowTools.getPlantingWindow")),
                        new HelpEntry("Histórico de cálculos",
                                "Os cálculos já gravados no talhão, do mais recente ao mais antigo, com o método, a origem dos teores e o resultado",
                                "O que já calculei no Talhão Norte?",
                                List.of("SoilCalculationHistoryTools.listSoilCalculationHistory"))));
    }

    /** Só ferramentas de cálculo e de consulta do ZARC, todas de leitura (menor privilégio). */
    @Bean
    public ChatClient soilCalculationAgent(ChatClient.Builder builder, SoilCalculationTools soilCalculationTools,
            PlantingWindowTools plantingWindowTools, SoilCalculationHistoryTools historyTools,
            SessionService sessionService, DocumentMaskingAdvisor documentMasking) {
        return ToolsAgentFactory.createWith(builder, sessionService, documentMasking, soilCalculationTools, plantingWindowTools,
                historyTools);
    }
}
