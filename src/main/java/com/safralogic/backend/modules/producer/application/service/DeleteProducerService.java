package com.safralogic.backend.modules.producer.application.service;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.cycle.domain.port.ActiveCycleOnProducerExistsPort;
import com.safralogic.backend.modules.producer.application.event.ProducerDeletedEvent;
import com.safralogic.backend.modules.producer.application.exception.ProducerBusinessException;
import com.safralogic.backend.modules.producer.application.exception.ProducerNotFoundException;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.modules.producer.domain.port.ProducerFindPort;
import com.safralogic.backend.modules.producer.domain.port.ProducerSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável pela exclusão (soft delete) de um produtor.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeleteProducerService {

    private final ProducerFindPort findPort;
    private final ProducerSavePort savePort;
    private final ActiveCycleOnProducerExistsPort cycleFindPort;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * Realiza o soft delete de um produtor: busca, desativa e salva.
     * Publica o evento ProducerDeletedEvent para inativação em cascata.
     *
     * @param id     ID do produtor a ser desativado
     * @param userId ID do usuário que solicitou a desativação
     * @throws ProducerNotFoundException se o produtor não existir ou estiver
     *                                   inativo
     */
    /** Uma transação só: se a cascata (ouvintes do evento) falhar, a exclusão volta junto. */
    @Transactional
    public void execute(Long id, String userId) {
        log.info("Iniciando soft delete de produtor: id={}, userId={}", id, userId);

        Producer producer = findPort.findById(id, userId)
                .orElseThrow(() -> new ProducerNotFoundException(ProducerErrorCode.PRODUCER_NOT_FOUND,
                        "Produtor não encontrado", id));

        // Depois da posse (quem não é dono recebe 404, nunca 409) e antes de desativar.
        if (cycleFindPort.existsActiveByProducerId(id)) {
            throw new ProducerBusinessException(ProducerErrorCode.PRODUCER_HAS_ACTIVE_CYCLE,
                    "Produtor com talhão em safra em andamento não pode ser excluído", String.valueOf(id));
        }

        producer.deactivate();
        savePort.save(producer);

        // Publica evento para cascata lógica de soft delete sem acoplamento direto
        log.info("Publicando evento para desativacao em cascata de fazendas do produtor: id={}, userId={}", id, userId);
        eventPublisher.publishEvent(new ProducerDeletedEvent(producer.getId(), userId));

        log.info("Produtor desativado com sucesso: id={}", id);
    }
}
