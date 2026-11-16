package com.safralogic.backend.modules.soilanalysis.application.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.domain.port.ActiveCycleFindPort;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisListPort;
import com.safralogic.backend.shared.pagination.SpringPages;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ListSoilAnalysesService {

    private final SoilAnalysisListPort listPort;
    private final ActiveCycleFindPort cycleFindPort;

    public Page<SoilAnalysis> execute(Long fieldId, Pageable pageable) {
        log.debug("Listando análises de solo do ciclo ativo: fieldId={}", fieldId);

        var cycleOptional = cycleFindPort.findActiveByFieldId(fieldId);
        if (cycleOptional.isEmpty()) {
            // Talhão sem safra ativa não tem laudos a mostrar: lista vazia, não erro.
            return Page.empty(pageable);
        }

        // EXT-09: entram também os laudos de outro talhão com amostra ligada a este.
        return SpringPages.toPage(
                listPort.listByCycleOrLinkedField(cycleOptional.get().getId(), fieldId, SpringPages.toQuery(pageable)), pageable);
    }
}
