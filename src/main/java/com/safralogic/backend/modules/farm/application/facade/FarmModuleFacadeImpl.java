package com.safralogic.backend.modules.farm.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.farm.application.service.*;
import com.safralogic.backend.modules.farm.domain.dto.CreateFarmDomainRequest;
import com.safralogic.backend.modules.farm.domain.dto.UpdateFarmDomainRequest;
import com.safralogic.backend.modules.farm.domain.entity.Farm;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Implementação da Facade do módulo Farm.
 * Orquestra os services individuais para cada operação CRUD.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FarmModuleFacadeImpl implements FarmModuleFacade {

    private final CreateFarmService createFarmService;
    private final FindFarmService findFarmService;
    private final ListFarmService listFarmService;
    private final UpdateFarmService updateFarmService;
    private final DeleteFarmService deleteFarmService;
    private final DeactivateFarmsByProducerIdService deactivateFarmsByProducerIdService;

    @Override
    public Farm createFarm(CreateFarmDomainRequest request) {
        log.info("Facade: delegando criacao de fazenda: producerId={}, userId={}", request.producerId(),
                request.userId());
        return createFarmService.execute(request);
    }

    @Override
    public Farm findFarmById(Long id, String userId) {
        log.debug("Facade: delegando busca de fazenda: id={}, userId={}", id, userId);
        return findFarmService.execute(id, userId);
    }

    @Override
    public Page<Farm> listFarmsByProducer(Long producerId, String userId, Pageable pageable) {
        log.debug("Facade: delegando listagem de fazendas: producerId={}, userId={}", producerId, userId);
        return listFarmService.execute(producerId, userId, pageable);
    }

    @Override
    public Farm updateFarm(UpdateFarmDomainRequest request) {
        log.info("Facade: delegando atualizacao de fazenda: id={}, userId={}", request.id(), request.userId());
        return updateFarmService.execute(request);
    }

    @Override
    public void deleteFarm(Long id, String userId) {
        log.info("Facade: delegando soft delete de fazenda: id={}, userId={}", id, userId);
        deleteFarmService.execute(id, userId);
    }

    @Override
    public void deactivateFarmsByProducerId(Long producerId, String userId) {
        log.info("Facade: delegando soft delete em cascata de fazendas do produtor: producerId={}, userId={}",
                producerId, userId);
        deactivateFarmsByProducerIdService.execute(producerId, userId);
    }
}
