package com.safralogic.backend.modules.reports.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.reports.domain.entity.Report;

/**
 * Busca SEM dono, só para a geração em segundo plano, que recebe o id do próprio pedido já autorizado.
 * Porta separada de propósito: o controller depende de {@link ReportFindPort}, que sempre filtra pelo
 * dono, e não tem como chamar esta por engano com um id vindo da URL.
 */
public interface ReportGenerationPort {

    Optional<Report> findById(Long id);
}
