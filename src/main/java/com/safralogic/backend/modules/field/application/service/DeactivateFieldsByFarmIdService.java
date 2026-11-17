package com.safralogic.backend.modules.field.application.service;

import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.field.application.event.FieldDeletedEvent;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldsByFarmReader;
import com.safralogic.backend.modules.field.domain.port.FieldSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável por inativar (Soft Delete) todos os talhões de uma
 * fazenda.
 * Utilizado na cascata de exclusões lógicas a partir dos módulos adjacentes.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeactivateFieldsByFarmIdService {

    private final FieldsByFarmReader farmReader;
    private final FieldSavePort savePort;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * Inativa logicamente todos os talhões associados ao farmId.
     * Publica eventos FieldDeletedEvent para cascata nos módulos inferiores.
     *
     * @param farmId O ID da fazenda que está sendo inativada
     * @param userId O usuário logado que deflagrou a ação
     */
    public void execute(Long farmId, String userId) {
        log.info("Iniciando inativacao em cascata de talhoes para a fazenda: farmId={}, userId={}", farmId, userId);

        List<Field> fields = farmReader.findByFarmId(farmId);

        if (fields.isEmpty()) {
            log.info("Nenhum talhao encontrado para inativar. farmId={}", farmId);
            return;
        }

        // Passo 1: Aplica o soft delete em memória e persiste em batch
        fields.forEach(Field::deactivate);
        savePort.saveAll(fields);

        // Passo 2: Publica eventos para cascata nos módulos inferiores (se houver)
        fields.forEach(field -> {
            log.info("Publicando evento de inativacao para talhao: id={}, userId={}", field.getId(), userId);
            eventPublisher.publishEvent(new FieldDeletedEvent(field.getId(), userId));
        });

        log.info("Inativados {} talhoes (e eventos de cascata publicados) da fazenda: farmId={}", fields.size(),
                farmId);
    }
}
