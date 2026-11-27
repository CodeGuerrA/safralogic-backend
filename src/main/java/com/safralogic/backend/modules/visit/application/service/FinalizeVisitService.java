package com.safralogic.backend.modules.visit.application.service;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.time.Instant;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.visit.application.exception.VisitNotFoundException;
import com.safralogic.backend.modules.visit.domain.dto.FinalizeVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.domain.port.VisitLockPort;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;

import com.safralogic.backend.shared.sync.ClientClock;
import com.safralogic.backend.shared.util.BrazilDateTime;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
// A leitura trava a visita e a gravação acontece na mesma transação: finalizar e editar simultâneos
// não desfazem a gravação um do outro. A conferência de dono continua na fachada, antes daqui.
@Transactional
public class FinalizeVisitService {

    private final VisitLockPort lockPort;
    private final VisitSavePort savePort;

    public Visit execute(FinalizeVisitDomainRequest request) {
        log.info("Finalizando visita: id={}", request.visitId());

        Visit visit = lockPort.findByIdForUpdate(request.visitId())
                .orElseThrow(() -> new VisitNotFoundException(request.visitId()));

        if (visit.getStatus() == VisitStatus.FINALIZED) {
            // Finalizar é um estado final absoluto (PUT): o reenvio do app offline devolve a visita
            // como está, sem refazer horaFim e sem erro. Não precisa de chave nem de coluna nova.
            log.info("Visita já finalizada, reenvio ignorado: id={}", request.visitId());
            return visit;
        }

        // Hora do campo (app offline) vale mais que a do envio; mais de 24 h no futuro é recusado.
        Instant clientInstant = ClientClock.requireNotFarFuture(request.finishedAt(), "finishedAt", Instant.now());
        visit.finish(clientInstant == null ? nowDateTime() : LocalDateTime.ofInstant(clientInstant, BrazilDateTime.ZONE),
                clientInstant);

        Visit saved = savePort.save(visit);
        log.info("Visita finalizada: id={}, dataFim={}, horaFim={}", saved.getId(), saved.getEndDate(), saved.getEndTime());
        return saved;
    }
}
