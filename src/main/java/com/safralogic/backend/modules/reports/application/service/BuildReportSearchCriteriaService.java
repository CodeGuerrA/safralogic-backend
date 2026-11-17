package com.safralogic.backend.modules.reports.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.application.facade.CycleIdSearch;
import com.safralogic.backend.modules.field.application.facade.FieldIdSearch;
import com.safralogic.backend.modules.reports.domain.dto.ReportSearchCriteria;

import lombok.RequiredArgsConstructor;

/**
 * Monta o que a busca do histórico pede ao banco. O relatório guarda só os ids de talhão e de safra, então os
 * módulos donos dizem quais ids do usuário casam com o texto (cada um já filtra o dono na própria consulta); a
 * consulta de relatórios fica só na tabela de relatórios.
 */
@Service
@RequiredArgsConstructor
public class BuildReportSearchCriteriaService {

    private final FieldIdSearch fieldIdSearch;
    private final CycleIdSearch cycleIdSearch;

    public ReportSearchCriteria build(String userId, String term) {
        return new ReportSearchCriteria(term, fieldIdSearch.findOwnedIdsByIdentification(userId, term),
                cycleIdSearch.findOwnedIdsByName(userId, term));
    }
}
