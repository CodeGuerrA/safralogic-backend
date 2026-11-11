package com.safralogic.backend.modules.reports.application.event;

import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;

/**
 * Pedido gravado em GENERATING, pronto para a montagem em segundo plano. Carrega o pedido inteiro porque a
 * tabela guarda só o primeiro talhão, e o PDF usa todos, o período e a observação.
 *
 * <p>O dono não vai no evento: é o generatedBy do relatório gravado, que a montagem relê.
 *
 * <p>Vive só em memória: se o servidor parar antes da montagem, o relatório fica em GENERATING e o
 * InterruptedReportsRecovery o marca FAILED no próximo início. Não há outbox de propósito: o usuário vê a
 * falha e pede de novo, nada fica inconsistente em silêncio.
 */
public record ReportRequestedEvent(Long reportId, GenerateReportDomainRequest request) {
}
