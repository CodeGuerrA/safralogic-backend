package com.safralogic.backend.modules.field.application.facade;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.field.application.service.*;
import com.safralogic.backend.modules.field.domain.dto.request.CreateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.dto.request.UpdateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.dto.request.UpdateFieldLocationDomainRequest;
import com.safralogic.backend.modules.field.domain.dto.response.FieldOwnerSummary;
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
    private final RestoreFieldService restoreFieldService;
    private final UpdateFieldLocationService updateFieldLocationService;
    private final ListFieldOwnerSummariesService listOwnerSummariesService;

    @Override
    public Field createField(CreateFieldDomainRequest request) {
        log.info("Facade: delegando criacao de talhao. farmId={}, userId={}", request.farmId(), request.userId());
        return createFieldService.execute(request);
    }

    @Override
    public Field findFieldById(Long id, String userId) {
        log.debug("Facade: delegando busca de talhao. id={}, userId={}", id, userId);
        return findFieldService.execute(id, userId);
    }

    @Override
    public Page<Field> listFields(Long farmId, String userId, Pageable pageable) {
        log.debug("Facade: delegando listagem de talhoes. farmId={}, userId={}", farmId, userId);
        return listFieldService.execute(farmId, userId, pageable);
    }

    @Override
    public Field updateField(UpdateFieldDomainRequest request) {
        log.info("Facade: delegando atualizacao de talhao. id={}, userId={}", request.id(), request.userId());
        return updateFieldService.execute(request);
    }

    @Override
    public Field updateFieldLocation(UpdateFieldLocationDomainRequest request) {
        log.info("Facade: delegando localizacao de talhao. id={}, userId={}", request.id(), request.userId());
        return updateFieldLocationService.execute(request);
    }

    @Override
    public Field restoreField(Long id, String userId) {
        log.info("Facade: delegando restauracao de talhao. id={}, userId={}", id, userId);
        return restoreFieldService.execute(id, userId);
    }

    @Override
    public void deleteField(Long id, String userId) {
        log.info("Facade: delegando soft delete de talhao. id={}, userId={}", id, userId);
        deleteFieldService.execute(id, userId);
    }

    @Override
    public List<FieldOwnerSummary> listOwnerSummaries(Collection<Long> fieldIds) {
        return listOwnerSummariesService.execute(fieldIds);
    }

    @Override
    public List<FieldOwnerSummary> listOwnerSummariesByUser(String userId) {
        return listOwnerSummariesService.byUser(userId);
    }
}
