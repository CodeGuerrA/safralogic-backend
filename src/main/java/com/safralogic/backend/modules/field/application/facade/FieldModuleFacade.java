package com.safralogic.backend.modules.field.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.field.domain.dto.request.CreateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.dto.request.UpdateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.dto.request.UpdateFieldLocationDomainRequest;
import com.safralogic.backend.modules.field.domain.entity.Field;

/**
 * Facade do módulo Field.
 * Centraliza a orquestração do caso de uso e simplifica os contratos com a API
 * ou outros módulos.
 */
public interface FieldModuleFacade {

    Field createField(CreateFieldDomainRequest request);

    Field findFieldById(Long id, String userId);

    Page<Field> listFields(Long farmId, String userId, Pageable pageable);

    Field updateField(UpdateFieldDomainRequest request);

    /** Grava o ponto do talhão no mapa; a posse é checada antes de carregar. */
    Field updateFieldLocation(UpdateFieldLocationDomainRequest request);

    void deleteField(Long id, String userId);

    /** Restaura um talhão excluído; a posse é checada antes de carregar. */
    Field restoreField(Long id, String userId);
}
