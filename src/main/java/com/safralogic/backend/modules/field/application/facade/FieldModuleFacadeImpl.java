package com.safralogic.backend.modules.field.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.field.application.service.*;
import com.safralogic.backend.modules.field.domain.dto.CreateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.dto.UpdateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.entity.Field;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Implementação da Facade do módulo Field.
 * Responsável por delegar as requisições oriundas da API (ou de outros módulos)
 * aos respectivos services de orquestração isolada (SRP).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FieldModuleFacadeImpl implements FieldModuleFacade {

    private final CreateFieldService createFieldService;
    private final FindFieldService findFieldService;
    private final ListFieldService listFieldService;
    private final UpdateFieldService updateFieldService;
    private final DeleteFieldService deleteFieldService;

    @Override
    public Field createField(CreateFieldDomainRequest request) {
        log.info("Facade: delegando criacao de talhao. farmId={}", request.farmId());
        return createFieldService.execute(request);
    }

    @Override
    public Field findFieldById(Long id) {
        log.debug("Facade: delegando busca de talhao. id={}", id);
        return findFieldService.execute(id);
    }

    @Override
    public Page<Field> listFieldsByFarm(Long farmId, Pageable pageable) {
        log.debug("Facade: delegando listagem de talhoes. farmId={}", farmId);
        return listFieldService.execute(farmId, pageable);
    }

    @Override
    public Field updateField(UpdateFieldDomainRequest request) {
        log.info("Facade: delegando atualizacao de talhao. id={}", request.id());
        return updateFieldService.execute(request);
    }

    @Override
    public void deleteField(Long id) {
        log.info("Facade: delegando soft delete de talhao. id={}", id);
        deleteFieldService.execute(id);
    }
}
