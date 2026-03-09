package com.safralogic.backend.modules.field.application.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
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
    private final FarmModuleFacade farmModuleFacade;

    public Page<Field> execute(Long farmId, String userId, Pageable pageable) {
        log.debug("Listando talhoes da fazenda: farmId={}, userId={}, page={}, size={}",
                farmId, userId, pageable.getPageNumber(), pageable.getPageSize());

        // Valida a existência da fazenda (e atrelado, o produtor)
        farmModuleFacade.findFarmById(farmId, userId);

        Page<Field> fields = listPort.findAllByFarmId(farmId, pageable);

        log.debug("Talhoes listados: farmId={}, total={}", farmId, fields.getTotalElements());
        return fields;
    }
}
