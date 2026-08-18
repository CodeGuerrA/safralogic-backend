package com.safralogic.backend.modules.farm.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.dto.request.UpdateFarmLocationDomainRequest;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.farm.domain.port.FarmUpdatePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável por gravar a coordenada geográfica de uma fazenda.
 *
 * A faixa válida não é checada aqui: quem a garante é o próprio domínio
 * (Farm.updateLocation), para que o invariante valha em qualquer caminho de
 * entrada — API, facade ou tools da IA.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateFarmLocationService {

    private final FarmFindPort findPort;
    private final FarmUpdatePort updatePort;

    /**
     * Grava a localização de uma fazenda existente do usuário.
     *
     * @param request dados da localização
     * @return fazenda atualizada
     * @throws FarmNotFoundException    se a fazenda não existir, estiver inativa
     *                                  ou pertencer a outro usuário
     * @throws IllegalArgumentException se a coordenada for inválida
     */
    public Farm execute(UpdateFarmLocationDomainRequest request) {
        log.info("Iniciando atualizacao de localizacao: farmId={}, userId={}", request.id(), request.userId());

        Farm farm = findPort.findById(request.id(), request.userId())
                .orElseThrow(() -> new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada",
                        request.id()));

        // A coordenada em si nunca vai para o log: dado sensível de propriedade rural.
        farm.updateLocation(request.latitude(), request.longitude());
        Farm updatedFarm = updatePort.update(farm);

        log.info("Localizacao da fazenda atualizada: farmId={}", updatedFarm.getId());
        return updatedFarm;
    }
}
