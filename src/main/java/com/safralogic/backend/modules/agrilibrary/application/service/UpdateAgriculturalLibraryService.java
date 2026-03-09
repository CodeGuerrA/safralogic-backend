package com.safralogic.backend.modules.agrilibrary.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.agrilibrary.application.validator.AgriculturalLibraryValidator;
import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.port.SaveAgriLibraryPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável pela atualização de itens na Biblioteca Agrícola.
 * Realiza a busca do item existente, valida as alterações propostas e persiste
 * as mudanças.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateAgriculturalLibraryService {

    private final FindAgriculturalLibraryService findService;
    private final SaveAgriLibraryPort savePort;
    private final AgriculturalLibraryValidator validator;

    /**
     * Atualiza um item da biblioteca com base nos dados fornecidos.
     *
     * @param id         Identificador único do item.
     * @param userId     Identificador do proprietário do dado (segurança).
     * @param updateData Objeto de domínio contendo as novas informações.
     * @return O item da biblioteca atualizado.
     */
    public AgriculturalLibrary execute(Long id, String userId, AgriculturalLibrary updateData) {
        log.info("Updating agricultural library item: id={}, userId={}", id, userId);

        AgriculturalLibrary existing = findService.execute(id, userId);

        validator.validateUpdate(existing, updateData);

        existing.setName(updateData.getName());
        existing.setType(updateData.getType());

        return savePort.save(existing);
    }
}
