package com.safralogic.backend.modules.field.application.facade;

import com.safralogic.backend.modules.field.domain.dto.request.UpdateFieldLocationDomainRequest;
import com.safralogic.backend.modules.field.domain.entity.Field;

/**
 * Facade do módulo Field.
 * Centraliza a orquestração do caso de uso e simplifica os contratos com a API
 * ou outros módulos. Quem está fora do módulo recebe só o papel que usa:
 * {@link OwnedFieldFinder}, {@link FieldRegistrar}, {@link FieldOwnerSummaryLister} ou
 * {@link FarmFieldPageLister}; a lista completa fica para o controlador.
 */
public interface FieldModuleFacade extends FarmFieldPageLister, FieldRegistrar, FieldOwnerSummaryLister {

    /** Grava o ponto do talhão no mapa; a posse é checada antes de carregar. */
    Field updateFieldLocation(UpdateFieldLocationDomainRequest request);

    void deleteField(Long id, String userId);

    /** Restaura um talhão excluído; a posse é checada antes de carregar. */
    Field restoreField(Long id, String userId);
}
