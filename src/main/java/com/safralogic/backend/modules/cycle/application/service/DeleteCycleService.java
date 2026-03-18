package com.safralogic.backend.modules.cycle.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.port.CycleDeletePort;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeleteCycleService {

    private final CycleFindPort findPort;
    private final CycleDeletePort deletePort;

    public void execute(Long id) {
        log.info("Deletando ciclo: id={}", id);
        findPort.findById(id).orElseThrow(() -> new CycleNotFoundException(id));
        deletePort.deleteById(id);
        log.info("Ciclo deletado: id={}", id);
    }
}
