package com.safralogic.backend.modules.reports.domain.enums;

/**
 * Por que o relatório não ficou pronto. Código estável para a tela e o app escolherem o texto, sem ler a
 * mensagem de exceção (que nunca vai para o cliente).
 */
public enum ReportFailureCode {
    /** Os dados não montaram o PDF. Repetir o mesmo pedido falharia de novo. */
    GENERATION_ERROR,
    /** O PDF ficou pronto, mas o armazenamento não o recebeu depois das tentativas. */
    STORAGE_UNAVAILABLE,
    /** A fila de geração estava cheia no momento do pedido. */
    SYSTEM_BUSY,
    /** O servidor reiniciou com o relatório em geração. */
    INTERRUPTED
}
