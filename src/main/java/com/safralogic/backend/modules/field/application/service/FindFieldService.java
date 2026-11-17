package com.safralogic.backend.modules.field.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldByIdReader;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável por buscar um talhão por ID.
 * Valida que a fazenda associada existe e está ativa,
 * o que implica na validação de que o produtor também está ativo.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FindFieldService {

    private final FieldByIdReader fieldReader;
    private final FarmFindPort farmFindPort;

    public Field execute(Long id, String userId) {
        log.debug("Buscando talhao por id={}, userId={}", id, userId);

        Field field = fieldReader.findById(id)
                .orElseThrow(
                        () -> new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", id));

        // Valida se a fazenda associada (e consequentemente o produtor) está ativa
        farmFindPort.findById(field.getFarmId(), userId)
                .orElseThrow(() -> new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado",
                        id)); // igual ao talhão inexistente: não revela que o id existe em outra conta

        log.debug("Talhao encontrado: id={}", id);
        return field;
    }
}
