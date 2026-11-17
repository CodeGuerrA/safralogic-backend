package com.safralogic.backend.modules.zarc.application.service;

import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.zarc.domain.dto.PlantingEvaluation;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow;

import lombok.RequiredArgsConstructor;

/**
 * Avalia uma data de plantio contra a janela do talhão (a mesma que a tela mostra: perfil salvo, solo do laudo,
 * município da fazenda). A regra de "dentro ou fora" é da própria janela ({@link FieldPlantingWindow#evaluate});
 * aqui só se monta a janela.
 */
@Service
@RequiredArgsConstructor
public class EvaluatePlantingService {

    private final FieldZarcContextResolver contextResolver;
    private final GetFieldPlantingWindowService windowService;

    /** Para quem só tem o id do talhão: lê o contexto (conferindo o dono) e avalia. */
    @Transactional(readOnly = true)
    public PlantingEvaluation execute(Long fieldId, String userId, LocalDate date, int cultivarCycleCode) {
        return execute(contextResolver.resolve(fieldId, userId), userId, date, cultivarCycleCode);
    }

    /** Para quem já resolveu o contexto do talhão: não lê o talhão nem o perfil de novo. */
    @Transactional(readOnly = true)
    public PlantingEvaluation execute(FieldZarcContext context, String userId, LocalDate date,
            int cultivarCycleCode) {
        FieldPlantingWindow window = windowService.execute(context, userId, null, null, null);
        return window.evaluate(date, cultivarCycleCode);
    }
}
