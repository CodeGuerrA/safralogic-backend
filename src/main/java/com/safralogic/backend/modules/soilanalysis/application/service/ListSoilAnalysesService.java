package com.safralogic.backend.modules.soilanalysis.application.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisListPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ListSoilAnalysesService {

    private final SoilAnalysisListPort listPort;
    private final CycleFindPort cycleFindPort;

    public Page<SoilAnalysis> execute(Long fieldId, Pageable pageable) {
        log.debug("Listando análises de solo do ciclo ativo: fieldId={}", fieldId);

        var cycleOptional = cycleFindPort.findActiveByFieldId(fieldId);
        if (cycleOptional.isEmpty()) {
            throw new CycleNotFoundException(
                    CycleErrorCode.CYCLE_NOT_FOUND_BY_FIELD_ID,
                    "Nenhum ciclo ativo para fieldId=" + fieldId,
                    null);
        }

        // EXT-09: entram também os laudos de outro talhão com amostra ligada a este.
        return listPort.listByCycleOrLinkedField(cycleOptional.get().getId(), fieldId, pageable);
    }
}
