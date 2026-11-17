package com.safralogic.backend.modules.field.application.facade;

import java.util.Collection;
import java.util.List;

import com.safralogic.backend.modules.field.domain.dto.response.FieldOwnerSummary;

/** Papel de quem lista talhão, fazenda e dono em lote (hoje, a geração de alertas). */
public interface FieldOwnerSummaryLister {

    /** Rotina do sistema (alertas): talhão, fazenda e dono dos ids dados; ignora inativos. */
    List<FieldOwnerSummary> listOwnerSummaries(Collection<Long> fieldIds);

    /** Alertas, na leitura: os talhões ativos de um usuário, com a fazenda. */
    List<FieldOwnerSummary> listOwnerSummariesByUser(String userId);
}
