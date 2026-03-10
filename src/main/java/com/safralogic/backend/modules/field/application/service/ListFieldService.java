package com.safralogic.backend.modules.field.application.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldListPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável por listar os talhões de uma fazenda, com paginação.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ListFieldService {

    private final FieldListPort listPort;
    private final FarmFindPort farmFindPort;

    public Page<Field> execute(Long farmId, String userId, Pageable pageable) {
        log.debug("Listando talhoes da fazenda: farmId={}, userId={}, page={}, size={}",
                farmId, userId, pageable.getPageNumber(), pageable.getPageSize());

        // Valida a existência da fazenda (e atrelado, o produtor)
        farmFindPort.findById(farmId, userId)
                .orElseThrow(() -> new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada",
                        farmId));

        Page<Field> fields = listPort.findAllByFarmId(farmId, pageable);

        log.debug("Talhoes listados: farmId={}, total={}", farmId, fields.getTotalElements());
        return fields;
    }
}
