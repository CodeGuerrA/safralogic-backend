package com.safralogic.backend.modules.ai.infrastructure.agent.config;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.ai.application.worker.core.HelpEntry;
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
                true, List.of(),
                List.of(
                        new HelpEntry("Produtores",
                                "Cadastrar, editar e listar produtores rurais",
                                "Cadastre um produtor",
                                List.of("ProducerTools.listProducers", "ProducerTools.createProducer", "ProducerTools.updateProducer"))));
    }

    @Bean
    public RouteGuide farmRouteGuide() {
        return new RouteGuide(RouteDecision.FARM,
                "- FARM: user wants to register, add or manage a farm/property/fazenda; also when the user wants to see or do "
                + "something about a farm WITHOUT saying exactly what (\"quero ver um histórico\", \"quero ver algo da minha fazenda\", "
                + "\"o que posso ver na fazenda Boa Vista\", \"menu da fazenda\"): FARM shows the farm menu as buttons",
                true, List.of(),
                List.of(
                        new HelpEntry("Fazendas",
                                "Cadastrar, editar e listar fazendas",
                                "Liste minhas fazendas",
                                List.of("FarmLookupTools.getFarms", "FarmTools.createFarm", "FarmTools.updateFarm", "FarmMenuTools.showFarmMenu"))));
    }

    @Bean
    public RouteGuide fieldRouteGuide() {
        return new RouteGuide(RouteDecision.FIELD,
                "- FIELD: user wants to register, add, list or manage a field/talhão; also when the user wants to see or do "
                + "something about a field WITHOUT saying exactly what (\"o que posso ver no talhão 01\", \"menu do talhão\"): "
                + "FIELD shows the field menu as buttons; and \"Escolha o talhão da fazenda X para: ...\" (from the farm menu) "
                + "is FIELD",
                true, List.of(),
                List.of(
                        new HelpEntry("Talhões",
                                "Cadastrar, editar e listar talhões de uma fazenda",
                                "Cadastre o Talhão Norte na Fazenda Esperança",
                                List.of("FieldLookupTools.listFields", "FieldTools.createField", "FieldTools.updateField",
                                        "FieldMenuTools.showFieldMenu"))));
    }

    @Bean
    public RouteGuide operationRouteGuide() {
        return new RouteGuide(RouteDecision.OPERATION,
                "- OPERATION: user asks about scheduled operations or wants to schedule/record a field operation (planting, harvest, spraying, fertilizing). A technical visit is NOT an operation: it is VISIT. Scheduling or rescheduling an agricultural operation (\"agende o plantio\", \"marque a colheita\", \"remarque a pulverização\") is OPERATION, even when the verb is \"agendar\" or \"marcar\". Also OPERATION: marking an operation as done (\"apliquei hoje\", \"conclua o plantio\", \"já colhi o talhão 1\"), registering the cost of an operation (\"a pulverização custou 1500 reais\"), the weather for an operation or a farm (\"posso pulverizar amanhã no talhão 1\", \"previsão do tempo da fazenda Boa Vista\"), and the user's alerts or what is late (\"tenho algum alerta\", \"o que está atrasado\"). Registering a cost is OPERATION, while asking the totals or the profit of a season is SEASON_RESULT; the weather for an operation is OPERATION, while checking a planting date against the ZARC is SOIL_CALCULATION.",
                true, List.of("Current Flow VISIT_ACTIVE + \"agende uma pulverização no talhão 3\" -> OPERATION"),
                List.of(
                        new HelpEntry("Operações",
                                "Agendar, consultar histórico (com hora e situação) e reagendar atividades de campo",
                                "Agende um plantio no Talhão Norte para 10/04 às 07h",
                                List.of("OperationTools.searchPendingOperationsByField", "OperationTools.rescheduleOperation", "OperationTools.listOperationsByFieldName", "OperationTools.listScheduledOperations", "OperationTools.createOperationByFieldName")),
                        new HelpEntry("Concluir operação",
                                "Marcar uma operação pendente como feita, com o relato do que foi feito; dá para desfazer",
                                "Conclua a pulverização do Talhão Norte: aplicado 2 L/ha, sem vento",
                                List.of("OperationCompletionTools.finalizeOperation")),
                        new HelpEntry("Custo da operação",
                                "Lançar o custo (R$) de uma operação e ver quais ainda estão sem custo",
                                "Lance R$ 1.500 de custo na pulverização do Talhão Norte",
                                List.of("OperationCostTools.registerOperationCost", "OperationCostLookupTools.listOperationsWithoutCost")),
                        new HelpEntry("Alertas",
                                "Ver e contar o que pede atenção: operação atrasada, risco de clima, laudo vencido",
                                "Quais alertas eu tenho?",
                                List.of("AlertTools.listAlerts", "AlertTools.countUnreadAlerts")),
                        new HelpEntry("Clima",
                                "Risco do tempo para uma operação numa data e previsão dos próximos dias da fazenda",
                                "Posso pulverizar amanhã no Talhão Norte?",
                                List.of("WeatherTools.assessOperationWeatherRisk", "WeatherTools.getFarmForecast"))));
    }

    @Bean
    public RouteGuide soilAnalysisRouteGuide() {
        return new RouteGuide(RouteDecision.SOIL_ANALYSIS,
                "- SOIL_ANALYSIS: user asks to list or read the soil analyses stored for a field or wants to extract data from a PDF; a calculation from an analysis is SOIL_CALCULATION",
                true, List.of(),
                List.of(
                        new HelpEntry("Análise de solo",
                                "Ler o PDF do laudo e listar ou extrair as análises do talhão",
                                "Liste as análises do Talhão Norte",
                                List.of("SoilAnalysisTools.listSoilAnalysesByField", "SoilAnalysisTools.extractSoilAnalysisData"))));
    }

    @Bean
    public RouteGuide visitRouteGuide() {
        return new RouteGuide(RouteDecision.VISIT,
                "- VISIT: user asks about technical visits (visita, visita tecnica) of a field, or wants to schedule, register (\"agendar\", \"marcar\", \"registrar\"), edit or finalize (\"finalize a visita\", \"encerre a visita\") one. It must name a visit/vistoria: \"marque uma visita no talhão 3\" or \"agende uma vistoria\" is VISIT, while \"agende o plantio no talhão 3\" is OPERATION.",
                true, List.of("Current Flow OPERATION_ACTIVE + \"agende uma visita técnica amanhã\" -> VISIT", "Current Flow SEASON_ACTIVE + \"quais visitas o talhão 2 teve?\" -> VISIT"),
                List.of(
                        new HelpEntry("Visitas",
                                "Consultar, agendar, editar o texto e finalizar as visitas técnicas, com Confirmar e Desfazer",
                                "Marque uma visita no Talhão Norte na sexta, para conferir a emergência",
                                List.of("VisitTools.listVisitsByField", "VisitTools.scheduleVisit", "VisitTools.editVisit",
                                        "VisitFinalizeTools.finalizeVisit"))));
    }

    @Bean
    public RouteGuide seasonRouteGuide() {
        return new RouteGuide(RouteDecision.SEASON_RESULT,
                "- SEASON_RESULT: user asks for the result of a crop season (safra) of a field: cost, profit, productivity, revenue, break-even, \"deu lucro\", \"quanto gastei\"; or wants to start the season of a field (\"inicie a safra do talhão 1\") or record its harvest (\"colhi 7200 sacas no talhão 1\", \"lance a colheita\"). Recording the bags harvested of a season is SEASON_RESULT, while scheduling the harvest work (\"agende a colheita\") is OPERATION.",
                true, List.of(),
                List.of(
                        new HelpEntry("Resultado da safra",
                                "Custo, produtividade e lucro da safra de um talhão",
                                "Qual o resultado da safra do Talhão Norte?",
                                List.of("SeasonTools.getSeasonResult")),
                        new HelpEntry("Safra: iniciar e colheita",
                                "Iniciar a safra do talhão e lançar a colheita (sacas, área e preço); a colheita dá para desfazer",
                                "Lance a colheita do Talhão Norte: 7.200 sacas a R$ 118,50",
                                List.of("SeasonLaunchTools.startSeason", "SeasonLaunchTools.recordHarvest"))));
    }

    @Bean
    public RouteGuide simpleAgroRouteGuide() {
        return new RouteGuide(RouteDecision.SIMPLE_AGRO,
                "- SIMPLE_AGRO: general agronomic questions (pests, diseases, management, technical terms, product registration, chemicals/agrofit)",
                false, List.of(),
                List.of(
                        new HelpEntry("Agronomia",
                                "Diagnóstico, identificação técnica e manejo com base Embrapa (RespondeAgro)",
                                "Minhas folhas de soja estão com manchas alaranjadas",
                                List.of("SimpleAgroTools.consultarEspecialistaManejo", "RespondeAgroApiTools.searchAgroKnowledge")),
                        new HelpEntry("Defensivos",
                                "Produtos registrados no AGROFIT/MAPA por cultura e alvo",
                                "Quais fungicidas registrados para ferrugem na soja?",
                                List.of("SimpleAgroTools.consultarLegislacaoAgrofit", "AgrofitTools.searchProdutosFormulados"))));
    }

    @Bean
    public RouteGuide resumeRouteGuide() {
        return new RouteGuide(RouteDecision.RESUME,
                "- RESUME: ONLY when the input has a \"Suspended Task: [STATE]\" line AND the message either asks to go back to that unfinished task (\"volta para o talhão\", \"continua o cadastro de antes\", \"retomar\") or, ONLY when Current Flow is not an active collection ({nonCollectionFlows}), is ONLY the data that task still needs, with no new request in it (suspended task FIELD_ACTIVE, a field registration, and the message \"12 hectares\" or \"soja\"; suspended task VISIT_ACTIVE and the message \"dia 20\"). A NEW request of the same kind (\"cadastre outro talhão\") is NOT a resume: use the normal category. Without a \"Suspended Task\" line, NEVER answer RESUME.",
                false, List.of());
    }
}
