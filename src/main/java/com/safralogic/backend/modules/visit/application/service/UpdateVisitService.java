package com.safralogic.backend.modules.visit.application.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.entity.VisitDiagnosticItem;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateVisitService {

    private final VisitFindPort findPort;
    private final VisitSavePort savePort;

    public Visit execute(UpdateVisitDomainRequest request, String usuarioId) {
        log.info("Atualizando visita: id={}", request.id());

        Visit visit = findPort.findById(request.id())
                .orElseThrow(() -> new VisitNotFoundException(request.id()));

        if (request.title() != null)
            visit.setTitle(request.title());
        if (request.diagnostico() != null)
            visit.setDiagnostico(request.diagnostico());
        if (request.atividades() != null)
            visit.setAtividades(request.atividades());
        if (request.proximasEtapas() != null)
            visit.setProximasEtapas(request.proximasEtapas());

        if (request.diagnosticos() != null) {
            List<VisitDiagnosticItem> items = request.diagnosticos().stream()
                    .map(d -> VisitDiagnosticItem.builder()
                            .agrilibraryId(d.agrilibraryId())
                            .nivel(d.nivel())
                            .build())
                    .toList();
            visit.setItems(items);
        }

        Visit saved = savePort.save(visit);
        log.info("Visita atualizada: id={}", saved.getId());
        return saved;
    }

}
