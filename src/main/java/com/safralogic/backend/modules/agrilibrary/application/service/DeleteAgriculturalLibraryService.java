package com.safralogic.backend.modules.agrilibrary.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.port.DeleteAgriLibraryPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeleteAgriculturalLibraryService {

    private final FindAgriculturalLibraryService findService;
    private final DeleteAgriLibraryPort deletePort;

    public void execute(Long id, String userId) {
        log.info("Deleting agricultural library item: id={}, userId={}", id, userId);

        // Garante que existe e pertence ao usuário antes de deletar
        AgriculturalLibrary existing = findService.execute(id, userId);

        deletePort.delete(existing.getId());
    }
}
