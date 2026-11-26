package com.safralogic.backend.modules.ai.infrastructure.agent.config;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.ai.application.worker.core.RouteGuide;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

/**
 * As rotas que o roteador já conhecia antes do cálculo de solo, cada uma com o seu trecho do prompt. Um
 * especialista novo traz o próprio {@link RouteGuide} na sua configuração e não mexe neste arquivo nem no
 * {@link AiConfig}. O texto é o do roteador, letra por letra (protegido por {@code RouterSystemPromptTest}).
 */
@Configuration
public class CoreRouteGuidesConfig {

    @Bean
    public RouteGuide producerRouteGuide() {
        return new RouteGuide(RouteDecision.PRODUCER,
                "- PRODUCER: user wants to register, list, view or manage a producer/farmer",
                true, List.of());
    }

    @Bean
    public RouteGuide farmRouteGuide() {
        return new RouteGuide(RouteDecision.FARM,
                "- FARM: user wants to register, add or manage a farm/property/fazenda",
                true, List.of());
    }

    @Bean
    public RouteGuide fieldRouteGuide() {
        return new RouteGuide(RouteDecision.FIELD,
                "- FIELD: user wants to register, add, list or manage a field/talhão",
                true, List.of());
    }

    @Bean
    public RouteGuide operationRouteGuide() {
        return new RouteGuide(RouteDecision.OPERATION,
                "- OPERATION: user asks about scheduled operations or wants to schedule/record a field operation (planting, harvest, spraying, fertilizing). A technical visit is NOT an operation: it is VISIT. Scheduling or rescheduling an agricultural operation (\"agende o plantio\", \"marque a colheita\", \"remarque a pulverização\") is OPERATION, even when the verb is \"agendar\" or \"marcar\". Also OPERATION: marking an operation as done (\"apliquei hoje\", \"conclua o plantio\", \"já colhi o talhão 1\"), registering the cost of an operation (\"a pulverização custou 1500 reais\"), the weather for an operation or a farm (\"posso pulverizar amanhã no talhão 1\", \"previsão do tempo da fazenda Boa Vista\"), and the user's alerts or what is late (\"tenho algum alerta\", \"o que está atrasado\"). Registering a cost is OPERATION, while asking the totals or the profit of a season is SEASON_RESULT; the weather for an operation is OPERATION, while checking a planting date against the ZARC is SOIL_CALCULATION.",
                true, List.of("Current Flow VISIT_ACTIVE + \"agende uma pulverização no talhão 3\" -> OPERATION"));
    }

    @Bean
    public RouteGuide soilAnalysisRouteGuide() {
        return new RouteGuide(RouteDecision.SOIL_ANALYSIS,
                "- SOIL_ANALYSIS: user asks about soil analyses or wants to extract data from a PDF",
                true, List.of());
    }

    @Bean
    public RouteGuide visitRouteGuide() {
        return new RouteGuide(RouteDecision.VISIT,
                "- VISIT: user asks about technical visits (visita, visita tecnica) of a field, or wants to schedule, register (\"agendar\", \"marcar\", \"registrar\") or edit one. It must name a visit/vistoria: \"marque uma visita no talhão 3\" or \"agende uma vistoria\" is VISIT, while \"agende o plantio no talhão 3\" is OPERATION.",
                true, List.of("Current Flow OPERATION_ACTIVE + \"agende uma visita técnica amanhã\" -> VISIT", "Current Flow SEASON_ACTIVE + \"quais visitas o talhão 2 teve?\" -> VISIT"));
    }

    @Bean
    public RouteGuide seasonRouteGuide() {
        return new RouteGuide(RouteDecision.SEASON_RESULT,
                "- SEASON_RESULT: user asks for the result of a crop season (safra) of a field: cost, profit, productivity, revenue, break-even, \"deu lucro\", \"quanto gastei\"",
                true, List.of());
    }

    @Bean
    public RouteGuide simpleAgroRouteGuide() {
        return new RouteGuide(RouteDecision.SIMPLE_AGRO,
                "- SIMPLE_AGRO: general agronomic questions (pests, diseases, management, technical terms, product registration, chemicals/agrofit)",
                false, List.of());
    }

    @Bean
    public RouteGuide resumeRouteGuide() {
        return new RouteGuide(RouteDecision.RESUME,
                "- RESUME: ONLY when the input has a \"Suspended Task: [STATE]\" line AND the message either asks to go back to that unfinished task (\"volta para o talhão\", \"continua o cadastro de antes\", \"retomar\") or, ONLY when Current Flow is not an active collection ({nonCollectionFlows}), is ONLY the data that task still needs, with no new request in it (suspended task FIELD_ACTIVE, a field registration, and the message \"12 hectares\" or \"soja\"; suspended task VISIT_ACTIVE and the message \"dia 20\"). A NEW request of the same kind (\"cadastre outro talhão\") is NOT a resume: use the normal category. Without a \"Suspended Task\" line, NEVER answer RESUME.",
                false, List.of());
    }
}
