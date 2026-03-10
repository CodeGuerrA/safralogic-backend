package com.safralogic.backend.modules.producer.application.service;

import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.producer.application.event.ProducerDeletedEvent;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.port.ProducerFindPort;
import com.safralogic.backend.modules.producer.domain.port.ProducerSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável por inativar (Soft Delete) todos os produtores de um
 * usuário.
 * Utilizado na cascata de exclusões lógicas originada no módulo User.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeactivateProducersByUserIdService {

    private final ProducerFindPort findPort;
    private final ProducerSavePort savePort;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * Inativa logicamente todos os produtores associados ao userId.
     * Publica eventos ProducerDeletedEvent para cascata nos módulos inferiores.
     *
     * @param userId O usuário logado que está sendo inativado
     */
    public void execute(String userId) {
        log.info("Iniciando inativacao em cascata de produtores para o usuario: userId={}", userId);

        List<Producer> producers = findPort.findByUserId(userId);

        if (producers.isEmpty()) {
            log.info("Nenhum produtor encontrado para inativar. userId={}", userId);
            return;
        }

        int count = 0;
        for (Producer producer : producers) {
            producer.deactivate();
            savePort.save(producer);

            // Publica evento para cascata lógica de soft delete sem acoplamento direto
            log.info("Publicando evento de inativacao para produtor: id={}, userId={}", producer.getId(), userId);
            eventPublisher.publishEvent(new ProducerDeletedEvent(producer.getId(), userId));

            count++;
        }

        log.info("Inativados {} produtores (e eventos de cascata publicados) do usuario: userId={}", count, userId);
    }
}
