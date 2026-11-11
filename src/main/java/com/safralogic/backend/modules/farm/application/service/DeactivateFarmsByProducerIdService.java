package com.safralogic.backend.modules.farm.application.service;

import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.event.FarmDeletedEvent;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.farm.domain.port.FarmSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável por inativar (Soft Delete) todas as fazendas de um
 * produtor.
 * Utilizado na cascata de exclusões lógicas a partir dos módulos adjacentes.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeactivateFarmsByProducerIdService {

    private final FarmFindPort findPort;
    private final FarmSavePort savePort;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * Inativa logicamente todas as fazendas associadas ao producerId.
     * Publica eventos FarmDeletedEvent para cascata nos módulos inferiores.
     *
     * @param producerId O ID do produtor que está sendo inativado
     * @param userId     O usuário logado que deflagrou a ação
     */
    public void execute(Long producerId, String userId) {
        log.info("Iniciando inativacao em cascata de fazendas para o produtor: producerId={}, userId={}", producerId,
                userId);

        List<Farm> farms = findPort.findByProducerId(producerId, userId);

        if (farms.isEmpty()) {
            log.info("Nenhuma fazenda encontrada para inativar. producerId={}", producerId);
            return;
        }

        // Passo 1: aplica o soft delete em memória em todas as fazendas do produtor e persiste em
        // batch
        farms.forEach(Farm::deactivate);
        savePort.saveAll(farms);

        // Passo 2: publica um evento por fazenda para acionar a cascata nos módulos
        // inferiores (talhão e operações)
        farms.forEach(farm -> {
            log.info("Publicando evento de inativacao para fazenda: id={}, userId={}", farm.getId(), userId);
            eventPublisher.publishEvent(new FarmDeletedEvent(farm.getId(), userId));
        });

        log.info("Inativadas {} fazendas (e eventos de cascata publicados) do produtor: producerId={}", farms.size(),
                producerId);
    }
}
