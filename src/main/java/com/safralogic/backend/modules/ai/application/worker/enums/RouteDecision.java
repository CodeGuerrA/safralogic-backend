package com.safralogic.backend.modules.ai.application.worker.enums;

/**
 * As rotas do assistente. Cada rota com especialista abre um fluxo, e esse vínculo mora só aqui: o especialista
 * ({@code Specialist.flow()}) e o prompt do roteador leem dele.
 */
public enum RouteDecision {
    PRODUCER(FlowState.REGISTRATION_ACTIVE),
    FARM(FlowState.FARM_ACTIVE),
    FIELD(FlowState.FIELD_ACTIVE),
    OPERATION(FlowState.OPERATION_ACTIVE),
    SOIL_ANALYSIS(FlowState.SOIL_ANALYSIS_ACTIVE),
    VISIT(FlowState.VISIT_ACTIVE),
    SEASON_RESULT(FlowState.SEASON_ACTIVE),
    /** Interpretar o laudo, calagem, gesso, adubação e ZARC de um talhão: só leitura, o servidor faz a conta. */
    SOIL_CALCULATION(FlowState.SOIL_CALCULATION_ACTIVE),
    /** Saldo dos insumos e extrato de movimentos do estoque: só leitura. */
    INVENTORY(FlowState.INVENTORY_ACTIVE),
    SIMPLE_AGRO(FlowState.SIMPLE_AGRO_ACTIVE),
    /** Não é uma área: a pessoa pede para voltar à tarefa em espera. Sem especialista e sem fluxo próprio. */
    RESUME(null);

    private final FlowState flow;

    RouteDecision(FlowState flow) {
        this.flow = flow;
    }

    /** O fluxo que a rota abre; {@code null} na rota sem especialista. */
    public FlowState flow() {
        return flow;
    }

    /** Se um especialista atende a rota; a única sem é a retomada, que devolve a conversa à tarefa em espera. */
    public boolean hasSpecialist() {
        return flow != null;
    }
}
