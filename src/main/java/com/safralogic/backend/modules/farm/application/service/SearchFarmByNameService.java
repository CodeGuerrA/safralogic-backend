package com.safralogic.backend.modules.farm.application.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class SearchFarmByNameService {

    private final FarmFindPort farmFindPort;

    public List<Farm> execute(String name, String userId) {
        log.debug("Buscando fazendas por nome: name={}, userId={}", name, userId);
        return farmFindPort.findByName(name, userId);
    }
}
