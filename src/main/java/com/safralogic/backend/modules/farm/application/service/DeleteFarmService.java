package com.safralogic.backend.modules.farm.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.farm.domain.port.FarmSavePort;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.producer.application.facade.ProducerModuleFacade;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável pela exclusão (soft delete) de uma fazenda.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeleteFarmService {

    private final FarmFindPort findPort;
    private final FarmSavePort savePort;
    private final ProducerModuleFacade producerModuleFacade;
    private final FieldModuleFacade fieldModuleFacade;

    /**
     * Realiza o soft delete de uma fazenda: busca, desativa e salva.
     *
     * @param id ID da fazenda a ser desativada
     * @throws FarmNotFoundException se a fazenda não existir ou estiver inativa
     */
    public void execute(Long id, String userId) {
        log.info("Iniciando soft delete de fazenda: id={}, userId={}", id, userId);

        Farm farm = findPort.findById(id, userId)
                .orElseThrow(
                        () -> new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada", id));

        // Valida se o produtor está ativo, caso contrário não faria sentido inativar
        // algo que já estaria inativado em cascata lógica.
        producerModuleFacade.findProducerById(farm.getProducerId(), userId);

        farm.deactivate();
        savePort.save(farm);

        // Cascata lógica de soft delete para módulos inferiores (Módulo de Talhão)
        log.info("Disparando desativacao em cascata para talhoes da fazenda: id={}, userId={}", id, userId);
        fieldModuleFacade.deactivateFieldsByFarmId(farm.getId(), userId);

        log.info("Fazenda desativada com sucesso (incluindo talhoes vinculados): id={}", id);
    }
}
