package com.safralogic.backend.modules.cycle.application.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleListPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ListCyclesService {

    private final CycleListPort listPort;

    public List<Cycle> execute(Long fieldId) {
        log.debug("Listando ciclos do talhao: fieldId={}", fieldId);
        return listPort.findAllByFieldId(fieldId);
    }
}
