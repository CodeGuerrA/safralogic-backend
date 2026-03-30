package com.safralogic.backend.modules.farm.application.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.domain.dto.response.FarmResponseDetails;
import com.safralogic.backend.modules.farm.domain.port.FarmListPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável por buscar todas as fazendas ativas de um usuário.
 * Retorna os detalhes formatados para a resposta (DTO).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FindFarmsByUserIdService {

    private final FarmListPort farmListPort;

    /**
     * Busca todas as fazendas ativas vinculadas a um userId.
     *
     * @param userId ID do usuário
     * @return lista de detalhes das fazendas
     */
    public List<FarmResponseDetails> execute(String userId) {
        log.debug("Buscando todas as fazendas do usuário: userId={}", userId);

        List<FarmResponseDetails> farms = farmListPort.findByUserId(userId);

        log.debug("Busca finalizada: userId={}, total={}", userId, farms.size());
        return farms;
    }
}
