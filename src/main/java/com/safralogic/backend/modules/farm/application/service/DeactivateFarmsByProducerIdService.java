package com.safralogic.backend.modules.farm.application.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.farm.domain.port.FarmSavePort;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;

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
    private final FieldModuleFacade fieldModuleFacade;

    /**
     * Inativa logicamente todas as fazendas associadas ao producerId.
     * Repassa o comando em cascata para o módulo de Talhões.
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

        int count = 0;
        for (Farm farm : farms) {
            farm.deactivate();
            savePort.save(farm);

            // Repassando a cascata para os módulos inferiores
            fieldModuleFacade.deactivateFieldsByFarmId(farm.getId(), userId);

            count++;
        }

        log.info("Inativadas {} fazendas (e cascada disparada) do produtor: producerId={}", count, producerId);
    }
}
