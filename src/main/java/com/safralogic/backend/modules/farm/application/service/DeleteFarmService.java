package com.safralogic.backend.modules.farm.application.service;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.cycle.domain.port.ActiveCycleOnFarmExistsPort;
import com.safralogic.backend.modules.farm.application.event.FarmDeletedEvent;
import com.safralogic.backend.modules.farm.application.exception.FarmBusinessException;
import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.farm.domain.port.FarmSavePort;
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
    private final ActiveCycleOnFarmExistsPort cycleFindPort;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * Realiza o soft delete de uma fazenda: busca, desativa e salva.
     *
     * @param id     ID da fazenda a ser desativada
     * @param userId ID do usuário que solicitou a desativação
     * @throws FarmNotFoundException se a fazenda não existir ou estiver inativa
     */
    /** Uma transação só: se a cascata (ouvintes do evento) falhar, a exclusão volta junto. */
    @Transactional
    public void execute(Long id, String userId) {
        log.info("Iniciando soft delete de fazenda: id={}, userId={}", id, userId);

        Farm farm = findPort.findById(id, userId)
                .orElseThrow(
                        () -> new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada", id));

        producerModuleFacade.findProducerById(farm.getProducerId(), userId);

        // Depois da posse (quem não é dono recebe 404, nunca 409) e antes de desativar.
        if (cycleFindPort.existsActiveByFarmId(id)) {
            throw new FarmBusinessException(FarmErrorCode.FARM_HAS_ACTIVE_CYCLE,
                    "Fazenda com talhão em safra em andamento não pode ser excluída", id);
        }

        farm.deactivate();
        savePort.save(farm);

        log.info("Publicando FarmDeletedEvent para cascata de talhoes: farmId={}, userId={}", farm.getId(), userId);
        eventPublisher.publishEvent(new FarmDeletedEvent(farm.getId(), userId));

        log.info("Fazenda desativada com sucesso (incluindo talhoes vinculados): id={}", id);
    }
}
