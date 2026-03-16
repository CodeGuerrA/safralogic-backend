package com.safralogic.backend.modules.agrilibrary.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.agrilibrary.application.service.*;
import com.safralogic.backend.modules.agrilibrary.domain.dto.CreateAgriLibraryDomainRequest;
import com.safralogic.backend.modules.agrilibrary.domain.dto.UpdateAgriLibraryDomainRequest;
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

    @Override
    public AgriculturalLibrary create(CreateAgriLibraryDomainRequest request) {
        log.debug("Facade create: name={}", request.name());
        return createService.execute(request);
    }

    @Override
    public AgriculturalLibrary findById(Long id, String userId) {
        log.debug("Facade findById: id={}", id);
        return findService.execute(id, userId);
    }

    @Override
    public AgriculturalLibrary update(UpdateAgriLibraryDomainRequest request) {
        log.debug("Facade update: id={}", request.id());
        return updateService.execute(request);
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

}
