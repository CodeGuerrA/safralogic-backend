package com.safralogic.backend.modules.agrilibrary.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.agrilibrary.application.exception.AgriLibraryNotFoundException;
import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriLibraryErrorCode;
import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class FindAgriculturalLibraryService {

    private final FindAgriLibraryPort findPort;

    public AgriculturalLibrary execute(Long id, String userId) {
        log.debug("Finding agricultural library item: id={}, userId={}", id, userId);

        return findPort.findByIdAndUserId(id, userId)
                .orElseThrow(() -> {
                    log.warn("Agricultural library item not found: id={}, userId={}", id, userId);
                    return new AgriLibraryNotFoundException(AgriLibraryErrorCode.AGRILIBRARY_NOT_FOUND,
                            "Biblioteca não encontrada", id);
                });
    }
}
