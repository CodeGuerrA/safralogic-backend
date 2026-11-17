package com.safralogic.backend.modules.field.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.dto.request.UpdateFieldLocationDomainRequest;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldByIdReader;
import com.safralogic.backend.modules.field.domain.port.FieldUpdatePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Grava o ponto de um talhão. A posse é conferida pela fazenda do usuário antes de qualquer gravação, e
 * talhão de outra conta responde igual a talhão inexistente (404). A faixa da coordenada é do domínio
 * (Field.updateLocation).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateFieldLocationService {

    private final FieldByIdReader fieldReader;
    private final FieldUpdatePort updatePort;
    private final FarmFindPort farmFindPort;

    public Field execute(UpdateFieldLocationDomainRequest request) {
        log.info("Iniciando localizacao de talhao: id={}, userId={}", request.id(), request.userId());

        Field field = fieldReader.findById(request.id())
                .orElseThrow(() -> notFound(request.id()));
        farmFindPort.findById(field.getFarmId(), request.userId())
                .orElseThrow(() -> notFound(request.id()));

        // A coordenada em si nunca vai para o log: dado sensível de propriedade rural.
        field.updateLocation(request.latitude(), request.longitude());
        return updatePort.update(field);
    }

    private static FieldNotFoundException notFound(Long id) {
        return new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", id);
    }
}
