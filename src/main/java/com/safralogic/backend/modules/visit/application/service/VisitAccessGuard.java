package com.safralogic.backend.modules.visit.application.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacade;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.visit.application.util.VisitPhotoList;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.RequiredArgsConstructor;

/**
 * Posse da visita (SEC-02): a visita é de quem é dono do talhão dela. Um lugar
 * só para a regra, usado por todas as entradas do módulo. A checagem do talhão
 * é a do FieldModuleFacade: outro usuário recebe "não encontrado".
 */
@Component
@RequiredArgsConstructor
public class VisitAccessGuard {

    private final FindVisitService findVisitService;
    private final VisitFindPort findPort;
    private final FieldModuleFacade fieldModuleFacade;
    private final CycleModuleFacade cycleModuleFacade;

    public Visit requireOwned(Long visitId, String userId) {
        Visit visit = findVisitService.execute(visitId);
        requireOwnedField(visit.getFieldId(), userId);
        return visit;
    }

    public void requireOwnedField(Long fieldId, String userId) {
        fieldModuleFacade.findFieldById(fieldId, userId);
    }

    /** O ciclo não guarda dono: a posse, conferida pelo módulo de ciclos, é a do talhão dele. */
    public void requireOwnedCycle(Long cycleId, String userId) {
        cycleModuleFacade.findById(cycleId, userId);
    }

    /**
     * A foto é pedida pela chave do objeto: ela precisa estar, exatamente, na
     * lista de uma visita do usuário. A busca no banco é por texto e só traz
     * candidatas; a chave exata é conferida aqui.
     */
    public void requireOwnedPhoto(String objectKey, String userId) {
        boolean owned = findPort.findAllWithPhoto(objectKey).stream()
                .filter(visit -> VisitPhotoList.keysOrEmpty(visit.getPhotos()).contains(objectKey))
                .anyMatch(visit -> ownsField(visit.getFieldId(), userId));
        if (!owned) {
            throw new VisitNotFoundException(null);
        }
    }

    private boolean ownsField(Long fieldId, String userId) {
        try {
            requireOwnedField(fieldId, userId);
            return true;
        } catch (BusinessException e) {
            if (e.getHttpStatus() == HttpStatus.NOT_FOUND) {
                return false;
            }
            throw e;
        }
    }
}
