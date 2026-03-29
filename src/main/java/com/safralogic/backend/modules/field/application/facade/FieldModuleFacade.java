package com.safralogic.backend.modules.field.application.facade;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.field.domain.dto.CreateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.dto.UpdateFieldDomainRequest;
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

    void deleteField(Long id, String userId);

    List<Field> findFieldsByFarmName(String farmName, String userId);
}
