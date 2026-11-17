package com.safralogic.backend.modules.cycle.application.service;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDate;

import java.time.Instant;
import java.time.LocalDate;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.domain.dto.CreateCycleDomainRequest;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.domain.port.ActiveCycleFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleReplayFindPort;
import com.safralogic.backend.modules.cycle.domain.port.CycleSavePort;
import com.safralogic.backend.modules.cycle.domain.service.GenerateCycleName;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.field.domain.port.FieldByIdReader;

import com.safralogic.backend.shared.sync.ClientClock;
import com.safralogic.backend.shared.sync.IdempotentCreation;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class CreateCycleService {

    private final CycleSavePort savePort;
    private final ActiveCycleFindPort activeCycleFindPort;
    private final CycleReplayFindPort cycleReplayFindPort;
    private final FieldByIdReader fieldReader;

    private final GenerateCycleName generateCycleName;

    /**
     * Inicia a safra. Com clientRequestId a criação é idempotente por usuário: o reenvio devolve a
     * safra da primeira vez (a checagem "já existe safra ativa" vem depois, senão o próprio reenvio
     * seria recusado); mesma chave em outro talhão é 409. Fica sem @Transactional de propósito (ver
     * IdempotentCreation).
     */
    public Cycle execute(CreateCycleDomainRequest request) {
        log.info("Iniciando criacao de ciclo: fieldId={}", request.fieldId());

        Field field = fieldReader.findById(request.fieldId())
                .orElseThrow(() -> new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND,
                        "Talhão não encontrado", request.fieldId()));

        return IdempotentCreation.run(request.clientRequestId(),
                () -> cycleReplayFindPort.findByCreatorAndClientRequestId(request.userId(), request.clientRequestId()),
                existing -> existing.isFromField(request.fieldId()),
                () -> create(request, field)).value();
    }

    private Cycle create(CreateCycleDomainRequest request, Field field) {

        if (field.getCurrentCrop() == null || field.getCurrentCrop().isBlank()) {
            throw new CycleBusinessException(CycleErrorCode.CYCLE_FIELD_HAS_NO_CROP,
                    "Talhão sem cultura definida: fieldId=" + request.fieldId());
        }

        activeCycleFindPort.findActiveByFieldId(request.fieldId()).ifPresent(active -> {
            throw new CycleBusinessException(CycleErrorCode.CYCLE_ACTIVE_ALREADY_EXISTS,
                    "Já existe ciclo ativo para o talhão: fieldId=" + request.fieldId());
        });

        // Data do campo (app offline, F8): a safra começou no dia em que a pessoa a iniciou, não no do envio.
        LocalDate now = request.startedOn() != null
                ? ClientClock.requireNotFarFuture(request.startedOn(), "startedOn", Instant.now())
                : nowDate();
        String name = generateCycleName.generate(field.getCurrentCrop(), now);

        Cycle newCycle = Cycle.builder()
                .fieldId(request.fieldId())
                .name(name)
                .culture(field.getCurrentCrop())
                .startDate(now)
                .status(CycleStatus.ACTIVE)
                .createdBy(request.userId())
                .clientRequestId(request.clientRequestId())
                .build();

        Cycle saved = savePort.save(newCycle);
        log.info("Ciclo criado: id={}, nome='{}', fieldId={}", saved.getId(), saved.getName(), saved.getFieldId());
        return saved;
    }
}
