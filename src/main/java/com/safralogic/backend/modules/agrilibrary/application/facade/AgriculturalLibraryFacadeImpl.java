package com.safralogic.backend.modules.agrilibrary.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.agrilibrary.application.service.*;
import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class AgriculturalLibraryFacadeImpl implements AgriculturalLibraryFacade {

    private final CreateAgriculturalLibraryService createService;
    private final FindAgriculturalLibraryService findService;
    private final UpdateAgriculturalLibraryService updateService;
    private final DeleteAgriculturalLibraryService deleteService;
    private final ListAgriculturalLibraryService listService;
    private final DeactivateLibrariesByUserIdService deactivateByUserIdService;

    @Override
    public AgriculturalLibrary create(AgriculturalLibrary entity) {
        log.debug("Facade create: name={}", entity.getName());
        return createService.execute(entity);
    }

    @Override
    public AgriculturalLibrary findById(Long id, String userId) {
        log.debug("Facade findById: id={}", id);
        return findService.execute(id, userId);
    }

    @Override
    public AgriculturalLibrary update(Long id, String userId, AgriculturalLibrary updateData) {
        log.debug("Facade update: id={}", id);
        return updateService.execute(id, userId, updateData);
    }

    @Override
    public void delete(Long id, String userId) {
        log.debug("Facade delete: id={}", id);
        deleteService.execute(id, userId);
    }

    @Override
    public Page<AgriculturalLibrary> search(String userId, AgriculturalLibraryType type, String name,
            Pageable pageable) {
        log.debug("Facade search: userId={}, type={}, name={}", userId, type, name);
        return listService.execute(userId, type, name, pageable);
    }

    @Override
    public void deactivateLibrariesByUserId(String userId) {
        log.debug("Facade deactivateLibrariesByUserId: userId={}", userId);
        deactivateByUserIdService.execute(userId);
    }
}
