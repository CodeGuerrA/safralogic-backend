package com.safralogic.backend.modules.ai.infrastructure.agent.event;

/**
 * Catálogo das ferramentas do chat e fonte única do que a pessoa lê no cartão: o nome em português, o texto de
 * carregamento e a chave do ícone (Lucide, kebab-case, de um conjunto fechado que o web e o app mapeiam).
 * Ferramenta nova sem linha aqui não compila, porque {@link ToolCalls} só aceita este tipo.
 *
 * <p>As que gravam dizem "Preparando" no carregamento: elas só montam a proposta, e a gravação espera o
 * Confirmar. O {@code toolName} é o nome técnico que o modelo chama; vai no campo {@code tool} do evento.
 */
public enum AssistantTool {
    ADJUST_STOCK("adjustStock", "Ajuste de estoque", "Preparando o ajuste do estoque…", "package"),
    ASSESS_OPERATION_WEATHER_RISK("assessOperationWeatherRisk", "Clima para a operação", "Conferindo a previsão para a operação…", "cloud-sun"),
    CONSULT_MANAGEMENT_EXPERT("consultarEspecialistaManejo", "Recomendação de manejo", "Consultando as diretrizes da Embrapa…", "graduation-cap"),
    CONSULT_AGROFIT_REGISTRY("consultarLegislacaoAgrofit", "Registro no MAPA", "Consultando o Agrofit…", "gavel"),
    COUNT_UNREAD_ALERTS("countUnreadAlerts", "Alertas não lidos", "Contando os alertas…", "bell"),
    CREATE_FARM("createFarm", "Cadastro de fazenda", "Preparando o cadastro da fazenda…", "tractor"),
    CREATE_FIELD("createField", "Cadastro de talhão", "Preparando o cadastro do talhão…", "circle-plus"),
    CREATE_OPERATION("createOperationByFieldName", "Agendamento de operação", "Preparando o agendamento…", "calendar-plus"),
    CREATE_PRODUCER("createProducer", "Cadastro de produtor", "Preparando o cadastro do produtor…", "user-plus"),
    EDIT_VISIT("editVisit", "Edição de visita", "Preparando a edição da visita…", "pencil"),
    EXTRACT_SOIL_ANALYSIS("extractSoilAnalysisData", "Leitura do laudo de solo", "Lendo o laudo…", "file-text"),
    FINALIZE_OPERATION("finalizeOperation", "Conclusão de operação", "Preparando a conclusão da operação…", "clipboard-check"),
    FINALIZE_VISIT("finalizeVisit", "Finalização de visita", "Preparando a finalização da visita…", "clipboard-check"),
    GET_FARM_FORECAST("getFarmForecast", "Previsão do tempo", "Buscando a previsão do tempo…", "cloud-sun"),
    GET_FARMS("getFarms", "Consulta de fazendas", "Buscando as fazendas…", "tractor"),
    SHOW_FARM_MENU("showFarmMenu", "Menu da fazenda", "Abrindo o menu da fazenda…", "tractor"),
    SHOW_FIELD_MENU("showFieldMenu", "Menu do talhão", "Abrindo o menu do talhão…", "map-pin"),
    GET_PLANTING_WINDOW("getPlantingWindow", "Janela de plantio do ZARC", "Buscando a janela de plantio…", "calendar"),
    GET_SEASON_RESULT("getSeasonResult", "Resultado da safra", "Calculando o resultado da safra…", "chart-column"),
    LIST_ALERTS("listAlerts", "Consulta de alertas", "Buscando os alertas…", "bell"),
    LIST_FIELDS("listFields", "Consulta de talhões", "Buscando os talhões…", "map-pin"),
    LIST_INVENTORY_ITEMS("listInventoryItems", "Consulta do estoque", "Buscando os insumos…", "package"),
    LIST_FIELD_OPERATIONS("listOperationsByFieldName", "Operações do talhão", "Buscando as operações do talhão…", "history"),
    LIST_OPERATIONS_WITHOUT_COST("listOperationsWithoutCost", "Operações sem custo", "Buscando as operações sem custo…", "coins"),
    LIST_PRODUCERS("listProducers", "Consulta de produtores", "Buscando os produtores…", "users"),
    LIST_SCHEDULED_OPERATIONS("listScheduledOperations", "Agenda de operações", "Consultando a agenda…", "calendar"),
    LIST_SOIL_ANALYSES("listSoilAnalysesByField", "Análises de solo do talhão", "Buscando as análises…", "microscope"),
    LIST_SOIL_CALCULATIONS("listSoilCalculationHistory", "Histórico de cálculos", "Buscando os cálculos do talhão…", "calculator"),
    LIST_STOCK_MOVEMENTS("listStockMovements", "Movimentações do estoque", "Buscando as movimentações…", "history"),
    LIST_FIELD_VISITS("listVisitsByField", "Visitas do talhão", "Buscando as visitas…", "clipboard-list"),
    RECORD_HARVEST("recordHarvest", "Lançamento da colheita", "Preparando o lançamento da colheita…", "wheat"),
    REGISTER_OPERATION_COST("registerOperationCost", "Custo da operação", "Preparando o custo da operação…", "coins"),
    REGISTER_STOCK_ENTRY("registerStockEntry", "Compra de insumo", "Preparando a entrada no estoque…", "package-plus"),
    RESCHEDULE_OPERATION("rescheduleOperation", "Remarcação de operação", "Preparando a remarcação…", "calendar"),
    SCHEDULE_VISIT("scheduleVisit", "Agendamento de visita", "Preparando o agendamento da visita…", "calendar-plus"),
    SEARCH_AGRO_KNOWLEDGE("searchAgroKnowledge", "Base técnica da Embrapa", "Consultando a base da Embrapa…", "sprout"),
    SEARCH_PENDING_OPERATIONS("searchPendingOperationsByField", "Operações pendentes", "Buscando as operações pendentes…", "search"),
    SEARCH_REGISTERED_PESTICIDES("searchProdutosFormulados", "Defensivos registrados", "Consultando o Agrofit…", "shield-check"),
    START_SEASON("startSeason", "Início de safra", "Preparando o início da safra…", "sprout"),
    UPDATE_FARM("updateFarm", "Edição de fazenda", "Preparando a edição da fazenda…", "pencil"),
    UPDATE_FIELD("updateField", "Edição de talhão", "Preparando a edição do talhão…", "pencil"),
    UPDATE_PRODUCER("updateProducer", "Edição de produtor", "Preparando a edição do produtor…", "pencil"),
    INTERPRET_SOIL_LAYER("interpretSoilLayer", "Interpretação do solo", "Interpretando a análise do solo…", "microscope"),
    RECOMMEND_FERTILIZATION("recommendFertilization", "Recomendação de adubação", "Calculando a adubação…", "sprout"),
    CALCULATE_LIMING("calculateLiming", "Cálculo de calagem", "Calculando a calagem…", "calculator"),
    CALCULATE_GYPSUM("calculateGypsum", "Cálculo de gessagem", "Calculando a gessagem…", "calculator"),
    EVALUATE_PLANTING_DATE("evaluatePlantingDate", "Avaliação da data de plantio", "Avaliando a data de plantio…", "calendar");

    private final String toolName;
    private final String label;
    private final String loading;
    private final String icon;

    AssistantTool(String toolName, String label, String loading, String icon) {
        this.toolName = toolName;
        this.label = label;
        this.loading = loading;
        this.icon = icon;
    }

    /** Nome técnico da ferramenta, o mesmo do {@code @Tool}. */
    public String toolName() {
        return toolName;
    }

    /** Nome em português, expressão nominal curta. */
    public String label() {
        return label;
    }

    /** Texto enquanto roda, no gerúndio e com reticências. */
    public String loading() {
        return loading;
    }

    /** Chave do ícone; o cliente cai em {@code settings} se não a conhecer. */
    public String icon() {
        return icon;
    }
}
