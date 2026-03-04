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
public class CreateAgriculturalLibraryService {

    private final SaveAgriLibraryPort savePort;
    private final AgriculturalLibraryValidator validator;

    public AgriculturalLibrary execute(AgriculturalLibrary entity) {
        log.info("Creating new agricultural library item: name={}, type={}, userId={}",
                entity.getName(), entity.getType(), entity.getUserId());

        validator.validateCreation(entity);
        return savePort.save(entity);
    }
}
