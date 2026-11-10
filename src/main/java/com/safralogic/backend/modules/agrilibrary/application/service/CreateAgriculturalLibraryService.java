package com.safralogic.backend.modules.agrilibrary.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.agrilibrary.application.exception.AgriLibraryBusinessException;
import com.safralogic.backend.modules.agrilibrary.domain.dto.CreateAgriLibraryDomainRequest;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriLibraryErrorCode;
import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.agrilibrary.domain.port.SaveAgriLibraryPort;

import com.safralogic.backend.shared.sync.IdempotentCreation;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável por criar um novo item na biblioteca agrícola.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CreateAgriculturalLibraryService {

    private final SaveAgriLibraryPort savePort;
    private final FindAgriLibraryPort findPort;

    /**
     * Cria um novo item na biblioteca e persiste no banco.
     *
     * @param request dados para criação
     * @return item criado
     */
    public AgriculturalLibrary execute(CreateAgriLibraryDomainRequest request) {
        log.info("Iniciando criacao de item na biblioteca: name={}, type={}, userId={}",
                request.name(), request.type(), request.userId());

        // Com clientRequestId o reenvio devolve o item da primeira vez; com nome ou tipo diferentes, 409.
        // Sem @Transactional de propósito (ver IdempotentCreation).
        AgriculturalLibrary saved = IdempotentCreation.run(request.clientRequestId(),
                () -> findPort.findByUserIdAndClientRequestId(request.userId(), request.clientRequestId()),
                existing -> existing.getName().equals(request.name()) && existing.getType() == request.type(),
                () -> {
                    // A busca por nome (usada pela visita) espera um único item: nome repetido é recusado.
                    if (findPort.existsActiveByName(request.userId(), request.name(), null)) {
                        throw new AgriLibraryBusinessException(AgriLibraryErrorCode.AGRILIBRARY_NAME_ALREADY_EXISTS,
                                "Já existe item ativo com o nome '" + request.name() + "' para o usuário", null);
                    }
                    AgriculturalLibrary entity = new AgriculturalLibrary();
                    entity.setName(request.name());
                    entity.setType(request.type());
                    entity.setUserId(request.userId());
                    entity.setClientRequestId(request.clientRequestId());
                    return savePort.save(entity);
                }).value();

        log.info("Item criado na biblioteca com sucesso: id={}, name={}", saved.getId(), saved.getName());
        return saved;
    }
}
