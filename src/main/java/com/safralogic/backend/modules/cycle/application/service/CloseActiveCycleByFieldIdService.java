package com.safralogic.backend.modules.cycle.application.service;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDate;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.domain.port.ActiveCycleFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Encerra a safra em andamento de um talhão que acabou de ser excluído.
 * Diferente do CompleteCycleService, não cobra visitas abertas nem operações
 * pendentes: a exclusão do talhão encerra a safra e as operações dele são
 * desativadas na mesma cascata. Visitas e laudos não mudam.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CloseActiveCycleByFieldIdService {

    private final ActiveCycleFindPort findPort;
    private final CycleSavePort savePort;

    public void execute(Long fieldId) {
        findPort.findActiveByFieldId(fieldId).ifPresentOrElse(cycle -> {
            cycle.complete(nowDate());
            savePort.save(cycle);
            log.info("Safra encerrada pela exclusao do talhao: cycleId={}, fieldId={}", cycle.getId(), fieldId);
        }, () -> log.info("Talhao sem safra em andamento, nada a encerrar: fieldId={}", fieldId));
    }
}
