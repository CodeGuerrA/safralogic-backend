package com.safralogic.backend.modules.ai.infrastructure.agent.event;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

/**
 * O catálogo bate com a tabela aprovada (catalogo.md, 27/11/2026). As cinco últimas linhas são as ferramentas
 * de cálculo do solo, que chamam {@code ToolCalls.track} por um método auxiliar e não estavam na tabela.
 */
class AssistantToolTest {

    private record Row(AssistantTool tool, String toolName, String label, String loading, String icon) {
    }

    private static Row row(AssistantTool tool, String toolName, String label, String loading, String icon) {
        return new Row(tool, toolName, label, loading, icon);
    }

    private static final List<Row> TABLE = List.of(
            row(AssistantTool.ADJUST_STOCK, "adjustStock", "Ajuste de estoque", "Preparando o ajuste do estoque…", "package"),
            row(AssistantTool.ASSESS_OPERATION_WEATHER_RISK, "assessOperationWeatherRisk", "Clima para a operação", "Conferindo a previsão para a operação…", "cloud-sun"),
            row(AssistantTool.CONSULT_MANAGEMENT_EXPERT, "consultarEspecialistaManejo", "Recomendação de manejo", "Consultando as diretrizes da Embrapa…", "graduation-cap"),
            row(AssistantTool.CONSULT_AGROFIT_REGISTRY, "consultarLegislacaoAgrofit", "Registro no MAPA", "Consultando o Agrofit…", "gavel"),
            row(AssistantTool.COUNT_UNREAD_ALERTS, "countUnreadAlerts", "Alertas não lidos", "Contando os alertas…", "bell"),
            row(AssistantTool.CREATE_FARM, "createFarm", "Cadastro de fazenda", "Preparando o cadastro da fazenda…", "tractor"),
            row(AssistantTool.CREATE_FIELD, "createField", "Cadastro de talhão", "Preparando o cadastro do talhão…", "circle-plus"),
            row(AssistantTool.CREATE_OPERATION, "createOperationByFieldName", "Agendamento de operação", "Preparando o agendamento…", "calendar-plus"),
            row(AssistantTool.CREATE_PRODUCER, "createProducer", "Cadastro de produtor", "Preparando o cadastro do produtor…", "user-plus"),
            row(AssistantTool.EDIT_VISIT, "editVisit", "Edição de visita", "Preparando a edição da visita…", "pencil"),
            row(AssistantTool.EXTRACT_SOIL_ANALYSIS, "extractSoilAnalysisData", "Leitura do laudo de solo", "Lendo o laudo…", "file-text"),
            row(AssistantTool.FINALIZE_OPERATION, "finalizeOperation", "Conclusão de operação", "Preparando a conclusão da operação…", "clipboard-check"),
            row(AssistantTool.FINALIZE_VISIT, "finalizeVisit", "Finalização de visita", "Preparando a finalização da visita…", "clipboard-check"),
            row(AssistantTool.GET_FARM_FORECAST, "getFarmForecast", "Previsão do tempo", "Buscando a previsão do tempo…", "cloud-sun"),
            row(AssistantTool.GET_FARMS, "getFarms", "Consulta de fazendas", "Buscando as fazendas…", "tractor"),
            row(AssistantTool.SHOW_FARM_MENU, "showFarmMenu", "Menu da fazenda", "Abrindo o menu da fazenda…", "tractor"),
            row(AssistantTool.SHOW_FIELD_MENU, "showFieldMenu", "Menu do talhão", "Abrindo o menu do talhão…", "map-pin"),
            row(AssistantTool.GET_PLANTING_WINDOW, "getPlantingWindow", "Janela de plantio do ZARC", "Buscando a janela de plantio…", "calendar"),
            row(AssistantTool.GET_SEASON_RESULT, "getSeasonResult", "Resultado da safra", "Calculando o resultado da safra…", "chart-column"),
            row(AssistantTool.LIST_ALERTS, "listAlerts", "Consulta de alertas", "Buscando os alertas…", "bell"),
            row(AssistantTool.LIST_FIELDS, "listFields", "Consulta de talhões", "Buscando os talhões…", "map-pin"),
            row(AssistantTool.LIST_INVENTORY_ITEMS, "listInventoryItems", "Consulta do estoque", "Buscando os insumos…", "package"),
            row(AssistantTool.LIST_FIELD_OPERATIONS, "listOperationsByFieldName", "Operações do talhão", "Buscando as operações do talhão…", "history"),
            row(AssistantTool.LIST_OPERATIONS_WITHOUT_COST, "listOperationsWithoutCost", "Operações sem custo", "Buscando as operações sem custo…", "coins"),
            row(AssistantTool.LIST_PRODUCERS, "listProducers", "Consulta de produtores", "Buscando os produtores…", "users"),
            row(AssistantTool.LIST_SCHEDULED_OPERATIONS, "listScheduledOperations", "Agenda de operações", "Consultando a agenda…", "calendar"),
            row(AssistantTool.LIST_SOIL_ANALYSES, "listSoilAnalysesByField", "Análises de solo do talhão", "Buscando as análises…", "microscope"),
            row(AssistantTool.LIST_SOIL_CALCULATIONS, "listSoilCalculationHistory", "Histórico de cálculos", "Buscando os cálculos do talhão…", "calculator"),
            row(AssistantTool.LIST_STOCK_MOVEMENTS, "listStockMovements", "Movimentações do estoque", "Buscando as movimentações…", "history"),
            row(AssistantTool.LIST_FIELD_VISITS, "listVisitsByField", "Visitas do talhão", "Buscando as visitas…", "clipboard-list"),
            row(AssistantTool.RECORD_HARVEST, "recordHarvest", "Lançamento da colheita", "Preparando o lançamento da colheita…", "wheat"),
            row(AssistantTool.REGISTER_OPERATION_COST, "registerOperationCost", "Custo da operação", "Preparando o custo da operação…", "coins"),
            row(AssistantTool.REGISTER_STOCK_ENTRY, "registerStockEntry", "Compra de insumo", "Preparando a entrada no estoque…", "package-plus"),
            row(AssistantTool.RESCHEDULE_OPERATION, "rescheduleOperation", "Remarcação de operação", "Preparando a remarcação…", "calendar"),
            row(AssistantTool.SCHEDULE_VISIT, "scheduleVisit", "Agendamento de visita", "Preparando o agendamento da visita…", "calendar-plus"),
            row(AssistantTool.SEARCH_AGRO_KNOWLEDGE, "searchAgroKnowledge", "Base técnica da Embrapa", "Consultando a base da Embrapa…", "sprout"),
            row(AssistantTool.SEARCH_PENDING_OPERATIONS, "searchPendingOperationsByField", "Operações pendentes", "Buscando as operações pendentes…", "search"),
            row(AssistantTool.SEARCH_REGISTERED_PESTICIDES, "searchProdutosFormulados", "Defensivos registrados", "Consultando o Agrofit…", "shield-check"),
            row(AssistantTool.START_SEASON, "startSeason", "Início de safra", "Preparando o início da safra…", "sprout"),
            row(AssistantTool.UPDATE_FARM, "updateFarm", "Edição de fazenda", "Preparando a edição da fazenda…", "pencil"),
            row(AssistantTool.UPDATE_FIELD, "updateField", "Edição de talhão", "Preparando a edição do talhão…", "pencil"),
            row(AssistantTool.UPDATE_PRODUCER, "updateProducer", "Edição de produtor", "Preparando a edição do produtor…", "pencil"),
            row(AssistantTool.INTERPRET_SOIL_LAYER, "interpretSoilLayer", "Interpretação do solo", "Interpretando a análise do solo…", "microscope"),
            row(AssistantTool.RECOMMEND_FERTILIZATION, "recommendFertilization", "Recomendação de adubação", "Calculando a adubação…", "sprout"),
            row(AssistantTool.CALCULATE_LIMING, "calculateLiming", "Cálculo de calagem", "Calculando a calagem…", "calculator"),
            row(AssistantTool.CALCULATE_GYPSUM, "calculateGypsum", "Cálculo de gessagem", "Calculando a gessagem…", "calculator"),
            row(AssistantTool.EVALUATE_PLANTING_DATE, "evaluatePlantingDate", "Avaliação da data de plantio", "Avaliando a data de plantio…", "calendar")
    );

    /** O conjunto fechado de ícones que o web e o app sabem desenhar. */
    private static final Set<String> ICONS = Set.of("bell", "calculator", "calendar", "calendar-plus", "chart-column",
            "circle-plus", "clipboard-check", "clipboard-list", "cloud-sun", "coins", "file-text", "gavel",
            "graduation-cap", "history", "map-pin", "microscope", "package", "package-plus", "pencil", "search",
            "settings", "shield-check", "sprout", "tractor", "user-plus", "users", "wheat");

    @Test
    void assistantTool_values_somenteAsDaTabelaAprovada() {
        assertThat(AssistantTool.values()).containsExactlyInAnyOrderElementsOf(TABLE.stream().map(Row::tool).toList());
        assertThat(TABLE).hasSize(47);
    }

    @Test
    void assistantTool_cadaConstante_carregaOsTextosDaSuaLinha() {
        for (Row row : TABLE) {
            assertThat(row.tool().toolName()).as(row.tool().name()).isEqualTo(row.toolName());
            assertThat(row.tool().label()).as(row.tool().name()).isEqualTo(row.label());
            assertThat(row.tool().loading()).as(row.tool().name()).isEqualTo(row.loading());
            assertThat(row.tool().icon()).as(row.tool().name()).isEqualTo(row.icon());
        }
    }

    @Test
    void assistantTool_textosEIcone_naoVaziosEIconeNoConjuntoFechado() {
        for (AssistantTool tool : AssistantTool.values()) {
            assertThat(tool.label()).as(tool.name()).isNotBlank();
            assertThat(tool.loading()).as(tool.name()).isNotBlank().endsWith("…");
            assertThat(ICONS).as(tool.name()).contains(tool.icon());
        }
    }

    @Test
    void assistantTool_toolName_naoRepete() {
        Set<String> names = new HashSet<>();
        Arrays.stream(AssistantTool.values()).forEach(t -> assertThat(names.add(t.toolName())).as(t.toolName()).isTrue());
    }
}
