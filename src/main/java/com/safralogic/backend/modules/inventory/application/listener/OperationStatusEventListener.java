package com.safralogic.backend.modules.inventory.application.listener;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.inventory.application.service.ConsumeOperationInputsService;
import com.safralogic.backend.modules.inventory.application.service.ReverseOperationInputsService;
import com.safralogic.backend.modules.operation.application.event.OperationCompletedEvent;
import com.safralogic.backend.modules.operation.application.event.OperationReopenedEvent;

import lombok.RequiredArgsConstructor;

/**
 * Liga o estoque à vida da operação sem que a operação conheça o estoque. {@code @EventListener} comum, e não
 * {@code @TransactionalEventListener}: precisa rodar DENTRO da transação de quem publicou, para que saldo
 * insuficiente desfaça a finalização, e para que a baixa e a finalização valham ou caiam juntas.
 */
@Component
@RequiredArgsConstructor
public class OperationStatusEventListener {

    private final ConsumeOperationInputsService consumeService;
    private final ReverseOperationInputsService reverseService;

    @EventListener
    public void onOperationCompleted(OperationCompletedEvent event) {
        consumeService.execute(event);
    }

    @EventListener
    public void onOperationReopened(OperationReopenedEvent event) {
        reverseService.execute(event);
    }
}
