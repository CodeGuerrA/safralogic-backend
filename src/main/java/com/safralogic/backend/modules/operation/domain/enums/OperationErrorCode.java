package com.safralogic.backend.modules.operation.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Códigos de erro para o módulo de Operação Agrícola.
 * Cada código mapeia para uma entrada no messages.properties.
 */
@Getter
@RequiredArgsConstructor
public enum OperationErrorCode {

    // erros de criação
    OPERATION_CREATION_FAILED("operation.creation.failed"),

    // erros de busca
    OPERATION_NOT_FOUND("operation.not.found"),

    // erros de atualização
    OPERATION_UPDATE_FAILED("operation.update.failed"),

    // erros de deleção
    OPERATION_DEACTIVATION_FAILED("operation.deactivation.failed"),

    // erros de leitura
    OPERATION_READ_FAILED("operation.read.failed"),

    // erros de negócio
    OPERATION_INVALID_AREA("operation.invalid.area"),

    /** Ação pedida não cabe no status atual (ex.: reagendar uma já concluída). */
    OPERATION_ALREADY_COMPLETED("operation.already.completed"),
    OPERATION_NOT_COMPLETED("operation.not.completed"),

    /** Finalizar exige o relato do que foi feito: ele é o histórico da safra. */
    OPERATION_COMPLETION_NOTES_REQUIRED("operation.completion.notes.required"),

    /** Operação já finalizada com outro relato: o relato do histórico só muda depois de reabrir. */
    OPERATION_COMPLETION_NOTES_CONFLICT("operation.completion.notes.conflict"),

    /** Operação sem safra (ciclo) ativa no talhão: é preciso iniciar uma safra antes. */
    OPERATION_NO_ACTIVE_CYCLE("operation.no.active.cycle"),

    /** Safra já encerrada: o encerramento exige zero operação pendente, então não nasce operação nova nela. */
    OPERATION_CYCLE_COMPLETED("operation.cycle.completed"),

    /** Custo fora do limite (negativo, mais de 2 casas ou mais de 10 dígitos inteiros). */
    OPERATION_INVALID_COST("operation.invalid.cost"),

    /** Safra encerrada: o custo da operação não muda mais (a conta econômica da safra já fechou). */
    OPERATION_COST_CYCLE_COMPLETED("operation.cost.cycle.completed"),

    /** clientRequestId já gasto por operação de outro talhão ou já excluída (a constraint o mantém preso). */
    OPERATION_CLIENT_REQUEST_ID_CONFLICT("operation.client-request-id-conflict");

    private final String messageKey;
}
