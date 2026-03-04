package com.safralogic.backend.modules.agrilibrary.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.agrilibrary.application.validator.AgriculturalLibraryValidator;
import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.port.SaveAgriLibraryPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateAgriculturalLibraryService {

    private final FindAgriculturalLibraryService findService;
    private final SaveAgriLibraryPort savePort;
    private final AgriculturalLibraryValidator validator;

    public AgriculturalLibrary execute(Long id, Long userId, AgriculturalLibrary updateData) {
        log.info("Updating agricultural library item: id={}, userId={}", id, userId);

        AgriculturalLibrary existing = findService.execute(id, userId);

        validator.validateUpdate(existing, updateData);

        existing.setName(updateData.getName());
        existing.setType(updateData.getType());

        return savePort.save(existing);
    }
}
