package com.safralogic.backend.modules.agrilibrary.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.agrilibrary.domain.dto.CreateAgriLibraryDomainRequest;
import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.port.SaveAgriLibraryPort;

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

    /**
     * Cria um novo item na biblioteca e persiste no banco.
     *
     * @param request dados para criação
     * @return item criado
     */
    public AgriculturalLibrary execute(CreateAgriLibraryDomainRequest request) {
        log.info("Iniciando criacao de item na biblioteca: name={}, type={}, userId={}",
                request.name(), request.type(), request.userId());

        AgriculturalLibrary entity = new AgriculturalLibrary();
        entity.setName(request.name());
        entity.setType(request.type());
        entity.setUserId(request.userId());

        AgriculturalLibrary saved = savePort.save(entity);

        log.info("Item criado na biblioteca com sucesso: id={}, name={}", saved.getId(), saved.getName());
        return saved;
    }
}
