package com.safralogic.backend.modules.field.application.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.field.domain.dto.response.FieldResponseDetails;
import com.safralogic.backend.modules.field.domain.port.FieldListPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável por buscar todos os talhões de uma fazenda pelo seu nome.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FindFieldByFarmNameService {

    private final FieldListPort listPort;

    public List<FieldResponseDetails> execute(String farmName, String userId) {
        log.debug("Executando busca de talhoes por nome da fazenda: farmName={}, userId={}", farmName, userId);
        return listPort.findByFarmName(farmName, userId);
    }
}
