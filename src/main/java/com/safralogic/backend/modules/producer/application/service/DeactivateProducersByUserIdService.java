package com.safralogic.backend.modules.producer.application.service;

import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.producer.application.event.ProducerDeletedEvent;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.port.ProducerListPort;
import com.safralogic.backend.modules.producer.domain.port.ProducerSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável por inativar (Soft Delete) todos os produtores de um
 * usuário.
 * Utilizado na cascata de exclusões lógicas originada no módulo User (User →
 * Producer → Farm → Field → Operation).
 *
 * <p>
 * Estratégia de performance: aplica soft delete em memória em todos os
 * produtores e persiste
 * em um único batch ({@code saveAll}), evitando N queries individuais. Em
 * seguida, publica
 * um evento {@code ProducerDeletedEvent} por produtor para propagar a cascata
 * aos módulos inferiores
 * sem criar acoplamento direto entre os módulos.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeactivateProducersByUserIdService {

    private final ProducerListPort listPort;
    private final ProducerSavePort savePort;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * Inativa logicamente todos os produtores associados ao userId.
     * Publica eventos {@code ProducerDeletedEvent} para cascata nos módulos
     * inferiores (Farm, Field, Operation).
     *
     * <p>
     * Os saves são feitos em batch antes da publicação dos eventos para garantir
     * que as entidades já estejam persistidas quando os listeners forem acionados.
     *
     * @param userId O ID do usuário sendo inativado
     */
    public void execute(String userId) {
        log.info("Iniciando inativacao em cascata de produtores para o usuario: userId={}", userId);

        List<Producer> producers = listPort.findByUserId(userId);

        if (producers.isEmpty()) {
            log.info("Nenhum produtor encontrado para inativar. userId={}", userId);
            return;
        }

        // Passo 1: aplica o soft delete em memória em todos os produtores e persiste em
        // batch
        producers.forEach(Producer::deactivate);
        savePort.saveAll(producers);

        // Passo 2: publica um evento por produtor para acionar a cascata nos módulos
        // inferiores (Farm)
        producers.forEach(producer -> {
            log.info("Publicando evento de inativacao para produtor: id={}, userId={}", producer.getId(), userId);
            eventPublisher.publishEvent(new ProducerDeletedEvent(producer.getId(), userId));
        });

        log.info("Inativados {} produtores (e eventos de cascata publicados) do usuario em batch: userId={}",
                producers.size(), userId);
    }
}
