package com.safralogic.backend.modules.field.application.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.field.domain.port.FieldSavePort;
import com.safralogic.backend.modules.operation.application.facade.OperationModuleFacade;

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

    private final FieldFindPort findPort;
    private final FieldSavePort savePort;
    private final OperationModuleFacade operationModuleFacade;

    /**
     * Inativa logicamente todos os talhões associados ao farmId.
     * Repassa o comando em cascata para o módulo de Operações.
     *
     * @param farmId O ID da fazenda que está sendo inativada
     * @param userId O usuário logado que deflagrou a ação
     */
    public void execute(Long farmId, String userId) {
        log.info("Iniciando inativacao em cascata de talhoes para a fazenda: farmId={}, userId={}", farmId, userId);

        List<Field> fields = findPort.findByFarmId(farmId);

        if (fields.isEmpty()) {
            log.info("Nenhum talhao encontrado para inativar. farmId={}", farmId);
            return;
        }

        int count = 0;
        for (Field field : fields) {
            field.deactivate();
            savePort.save(field);

            // Repassando a cascata para os módulos inferiores
            operationModuleFacade.deactivateOperationsByFieldId(field.getId(), userId);

            count++;
        }

        log.info("Inativados {} talhoes (e cascata disparada) da fazenda: farmId={}", count, farmId);
    }
}
