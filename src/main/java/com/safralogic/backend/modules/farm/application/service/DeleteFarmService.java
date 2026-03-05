package com.safralogic.backend.modules.farm.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.farm.domain.port.FarmSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;

/**
 * Serviço responsável pela exclusão (soft delete) de uma fazenda.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeleteFarmService {

    private final FarmFindPort findPort;
    private final FarmSavePort savePort;

    /**
     * Realiza o soft delete de uma fazenda: busca, desativa e salva.
     *
     * @param id ID da fazenda a ser desativada
     * @throws FarmNotFoundException se a fazenda não existir ou estiver inativa
     */
    public void execute(Long id) {
        log.info("Iniciando soft delete de fazenda: id={}", id);

        Farm farm = findPort.findById(id)
                .orElseThrow(() -> new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada", id));

        farm.deactivate();
        savePort.save(farm);

        log.info("Fazenda desativada com sucesso: id={}", id);
    }
}
