package com.safralogic.backend.modules.field.application.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldListPort;
import com.safralogic.backend.shared.pagination.SpringPages;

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
        // O pageable inteiro, e não getPageNumber(): a página sem limite (Pageable.unpaged(), que o assistente
        // usa para achar o talhão pelo nome) lança UnsupportedOperationException nesses métodos.
        log.debug("Listando talhoes: farmId={}, userId={}, pageable={}", farmId, userId, pageable);

        // Se o farmId for enviado, valida a existência da fazenda para o usuário
        if (farmId != null) {
            farmFindPort.findById(farmId, userId)
                    .orElseThrow(() -> new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada",
                            farmId));
        }

        Page<Field> fields = SpringPages.toPage(
                listPort.findAll(farmId, userId, SpringPages.toQuery(pageable)), pageable);

        log.debug("Talhoes listados: farmId={}, userId={}, total={}", farmId, userId, fields.getTotalElements());
        return fields;
    }
}
