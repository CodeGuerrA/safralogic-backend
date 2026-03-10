package com.safralogic.backend.modules.farm.application.listener;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.farm.application.service.DeactivateFarmsByProducerIdService;
import com.safralogic.backend.modules.producer.application.event.ProducerDeletedEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Listener responsável por interceptar o evento de inativação de um produtor
 * e disparar a inativação em cascata das fazendas vinculadas.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProducerDeletedEventListener {

    private final DeactivateFarmsByProducerIdService deactivateFarmsByProducerIdService;

    /**
     * Intercepta o evento de deleção de um produtor para efetuar o soft delete
     * em cascata de todas as fazendas daquele produtor.
     * Utiliza a mesma transação corrente de forma síncrona.
     *
     * @param event Evento contendo os dados do produtor inativado.
     */
    @EventListener
    public void onProducerDeleted(ProducerDeletedEvent event) {
        log.info("Evento recebido: ProducerDeletedEvent para producerId={}, userId={}", 
                 event.producerId(), event.userId());
                 
        deactivateFarmsByProducerIdService.execute(event.producerId(), event.userId());
        
        log.info("Inativacao em cascata das fazendas processada com sucesso para producerId={}", 
                 event.producerId());
    }
}
