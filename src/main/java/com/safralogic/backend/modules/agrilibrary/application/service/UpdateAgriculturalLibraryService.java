package com.safralogic.backend.modules.agrilibrary.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.port.UpdateAgriLibraryPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável por atualizar os dados de um item da biblioteca agrícola.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateAgriculturalLibraryService {

    private final FindAgriculturalLibraryService findService;
    private final UpdateAgriLibraryPort updatePort;

    /**
     * Atualiza os dados de um item existente na biblioteca.
     *
     * @param id         Identificador do item
     * @param userId     Identificador do usuário
     * @param updateData Entidade com os novos dados
     * @return item atualizado
     */
    public AgriculturalLibrary execute(Long id, String userId, AgriculturalLibrary updateData) {
        log.info("Iniciando atualizacao de item da biblioteca: id={}, userId={}", id, userId);

        AgriculturalLibrary existing = findService.execute(id, userId);

        existing.setName(updateData.getName());
        existing.setType(updateData.getType());
        existing.setScientificName(updateData.getScientificName());
        existing.setDescription(updateData.getDescription());
        existing.setSymptoms(updateData.getSymptoms());
        existing.setControlMeasures(updateData.getControlMeasures());

        return updatePort.update(existing);
    }
}
