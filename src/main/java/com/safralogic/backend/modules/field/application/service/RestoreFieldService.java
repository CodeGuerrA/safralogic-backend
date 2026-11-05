package com.safralogic.backend.modules.field.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.field.domain.port.FieldRestorePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Desfaz a exclusão de um talhão (§2.4: exclusão não apaga trabalho de campo feito sem sinal).
 * Idempotente: talhão já ativo e do usuário volta como está. A posse é conferida antes de qualquer
 * carga: talhão de outra conta, ou de fazenda excluída, é "não encontrado".
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RestoreFieldService {

    private final FieldFindPort findPort;
    private final FarmFindPort farmFindPort;
    private final FieldRestorePort restorePort;

    public Field execute(Long id, String userId) {
        log.info("Restaurando talhao: id={}, userId={}", id, userId);

        var active = findPort.findById(id);
        if (active.isPresent()) {
            Field field = active.get();
            farmFindPort.findById(field.getFarmId(), userId)
                    .orElseThrow(() -> new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND,
                            "Fazenda não encontrada", field.getFarmId()));
            return field;
        }
        return restorePort.restore(id, userId)
                .orElseThrow(() -> new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND,
                        "Talhão não encontrado", id));
    }
}
