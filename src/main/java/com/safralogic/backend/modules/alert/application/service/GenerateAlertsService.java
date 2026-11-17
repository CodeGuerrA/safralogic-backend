package com.safralogic.backend.modules.alert.application.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.alert.domain.entity.Alert;
import com.safralogic.backend.modules.alert.domain.port.AlertSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * A rotina (de hora em hora): olha as operações e os laudos de todos os usuários, grava os alertas novos e tira
 * da lista os que não valem mais. Além dela, {@link #generateForUser} confere atraso e laudo de um usuário na
 * hora em que ele abre o sino ou a lista.
 *
 * Cada causa de alerta é uma {@link AlertCandidateSource}; este serviço só percorre as fontes e grava.
 * Idempotente: cada alerta tem uma chave (tipo, objeto e, onde muda o fato, a data) e o que já existe, lido ou
 * resolvido, não é gravado de novo. Rodar duas vezes no mesmo dia, ou em duas instâncias, não duplica nada.
 * Cada alerta é gravado sozinho e cada falha é isolada: uma previsão que não veio ou um usuário com dado ruim
 * não derruba o resto.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GenerateAlertsService {

    public record Summary(int created, int alreadyExisting, int failed, int resolved) {
    }

    private final List<AlertCandidateSource> sources;
    private final AlertSavePort savePort;
    private final ReconcileAlertsService reconcileService;
    private final Clock clock;

    public Summary execute() {
        LocalDate today = LocalDate.now(clock);
        int[] counts = new int[3]; // created, existing, failed

        // Cada fase falha sozinha: operação fora do ar não impede o aviso de laudo nem a conferência dos abertos.
        for (AlertCandidateSource source : sources) {
            runPhase(source.phase(), counts, () -> source.forEachCandidate(today, alert -> save(alert, counts)));
        }
        int[] resolved = new int[1];
        runPhase("reconcile", counts, () -> resolved[0] = reconcileService.reconcileDaily());

        Summary summary = new Summary(counts[0], counts[1], counts[2], resolved[0]);
        log.info("context=GenerateAlertsService, action=execute, result=done, created={}, alreadyExisting={}, failed={}, resolved={}",
                summary.created(), summary.alreadyExisting(), summary.failed(), summary.resolved());
        return summary;
    }

    private void runPhase(String phase, int[] counts, Runnable body) {
        try {
            body.run();
        } catch (RuntimeException e) {
            counts[2]++;
            log.error("context=GenerateAlertsService, action=phase, phase={}, result=failed", phase, e);
        }
    }

    /**
     * O que é barato, para um usuário só, na hora em que ele abre o sino ou a lista: operação atrasada e laudo
     * vencido, pela mesma regra da rotina. Sem clima (previsão externa): esse fica com a rotina de hora em hora.
     * Idempotente e sem lançar: cada fase falha sozinha e vai para o log. O usuário vem do token, nunca de parâmetro.
     */
    public Summary generateForUser(String userId) {
        LocalDate today = LocalDate.now(clock);
        int[] counts = new int[3];
        for (AlertCandidateSource source : sources) {
            runPhase(source.phase() + "ForUser", counts,
                    () -> source.forEachCandidateOf(userId, today, alert -> save(alert, counts)));
        }
        return new Summary(counts[0], counts[1], counts[2], 0);
    }

    private void save(Alert alert, int[] counts) {
        try {
            counts[savePort.saveIfAbsent(alert) ? 0 : 1]++;
        } catch (RuntimeException e) {
            counts[2]++;
            log.warn("context=GenerateAlertsService, action=save, result=failed, type={}", alert.getType(), e);
        }
    }
}
