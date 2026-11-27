package com.safralogic.backend.modules.visit.application.service;

import java.time.LocalDate;
import java.time.LocalTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.port.VisitLockPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Reabre uma visita finalizada só se ela continua finalizada com o fim que se espera (o que a finalização gravou). A
 * primeira operação é a leitura com trava, e a conferência roda sobre a linha travada, na mesma transação da gravação:
 * conferir numa leitura solta deixaria uma janela em que outra edição entra e a reabertura a apagaria. O dono é
 * conferido na fachada, antes daqui.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class ReopenVisitService {

    private final VisitLockPort lockPort;
    private final VisitSavePort savePort;

    public Visit execute(Long visitId, LocalDate expectedEndDate, LocalTime expectedEndTime) {
        Visit visit = lockPort.findByIdForUpdate(visitId).orElseThrow(() -> new VisitNotFoundException(visitId));
        if (!visit.isFinishedAt(expectedEndDate, expectedEndTime)) {
            throw new VisitBusinessException(VisitErrorCode.VISIT_FINISH_CHANGED,
                    "A visita mudou depois de finalizada: id=" + visitId);
        }
        visit.reopen();
        Visit saved = savePort.save(visit);
        log.info("Visita reaberta: id={}", saved.getId());
        return saved;
    }
}
