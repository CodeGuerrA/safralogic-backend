package com.safralogic.backend.modules.agrilibrary.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.agrilibrary.application.exception.AgriLibraryBusinessException;
import com.safralogic.backend.modules.agrilibrary.domain.dto.UpdateAgriLibraryDomainRequest;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriLibraryErrorCode;
import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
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
    private final FindAgriLibraryPort findPort;

    /**
     * Atualiza os dados de um item existente na biblioteca.
     *
     * @param request dados para atualização
     * @return item atualizado
     */
    public AgriculturalLibrary execute(UpdateAgriLibraryDomainRequest request) {
        log.info("Iniciando atualizacao de item da biblioteca: id={}, userId={}", request.id(), request.userId());

        AgriculturalLibrary existing = findService.execute(request.id(), request.userId());

        if (findPort.existsActiveByName(request.userId(), request.name(), request.id())) {
            throw new AgriLibraryBusinessException(AgriLibraryErrorCode.AGRILIBRARY_NAME_ALREADY_EXISTS,
                    "Já existe outro item ativo com o nome '" + request.name() + "' para o usuário", request.id());
        }

        existing.update(request.name(), request.type());

        AgriculturalLibrary updated = updatePort.update(existing);

        log.info("Item da biblioteca atualizado com sucesso: id={}", request.id());
        return updated;
    }
}
