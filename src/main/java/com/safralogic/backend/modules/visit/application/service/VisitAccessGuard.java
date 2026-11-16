package com.safralogic.backend.modules.visit.application.service;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacade;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.port.VisitPhotoLookupPort;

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
    private final VisitPhotoLookupPort photoLookupPort;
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
     * Safra encerrada é só leitura: depois da posse da visita, a safra dela precisa estar em andamento (422 se
     * encerrada). Visita antiga, sem safra, não tem o que conferir. Confere a posse da safra também (404).
     */
    public void requireWritableCycle(Long cycleId, String userId) {
        if (cycleId != null) {
            cycleModuleFacade.requireWritable(cycleId, userId);
        }
    }

    /**
     * A foto é pedida pela chave do objeto: ela precisa estar, exatamente, na lista de uma visita do
     * usuário. A busca no banco já é restrita às visitas dele (chave curta ou inventada não percorre outras
     * contas) e é por texto, então só traz candidatas; a chave exata é conferida aqui. Foto de outra conta,
     * chave inválida e foto inexistente respondem igual.
     */
    public void requireOwnedPhoto(String objectKey, String userId) {
        boolean owned = photoLookupPort.findAllWithPhoto(objectKey, userId).stream()
                .anyMatch(visit -> visit.getPhotos().contains(objectKey));
        if (!owned) {
            throw new VisitNotFoundException(null);
        }
    }
}
