package com.safralogic.backend.modules.zarc.application.service;

import java.util.Optional;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.application.facade.FieldActiveCycleReader;
import com.safralogic.backend.modules.cycle.domain.dto.CycleRef;
import com.safralogic.backend.modules.field.application.facade.FieldReader;
import com.safralogic.backend.modules.field.domain.dto.FieldSummary;
import com.safralogic.backend.modules.zarc.domain.dto.ActiveSeasonPlan;
import com.safralogic.backend.modules.zarc.domain.port.ZarcCyclePlanReader;
import com.safralogic.backend.modules.zarc.domain.port.ZarcFieldProfileReader;

import lombok.RequiredArgsConstructor;

/**
 * O contexto do talhão que a janela, a avaliação e o plano compartilham: o talhão (404 para o de outra conta, pela
 * facade de talhão), o perfil ZARC salvo e o plano da safra em andamento. Um lugar só monta esse contexto, para a
 * tela e o retrato da operação nunca divergirem.
 */
@Service
@RequiredArgsConstructor
public class FieldZarcContextResolver {

    private final FieldReader fieldReader;
    private final ZarcFieldProfileReader profileReader;
    private final FieldActiveCycleReader activeCycleReader;
    private final ZarcCyclePlanReader planReader;

    public FieldZarcContext resolve(Long fieldId, String userId) {
        FieldSummary field = fieldReader.findFieldById(fieldId, userId);
        return new FieldZarcContext(field, profileReader.findByFieldId(fieldId));
    }

    /**
     * O plano da safra em andamento do talhão do contexto; vazio sem safra ativa ou sem plano. Não lê o talhão de novo:
     * o contexto já o trouxe conferido.
     */
    public Optional<ActiveSeasonPlan> activePlan(FieldZarcContext context) {
        return activeCycleReader.findActiveCycleOf(context.field().fieldId())
                .map(CycleRef::cycleId)
                .flatMap(cycleId -> planReader.findByCycleId(cycleId)
                        .map(plan -> new ActiveSeasonPlan(cycleId, plan)));
    }
}
