package com.safralogic.backend.modules.alert.domain.port;

/**
 * De onde o módulo lê as operações pendentes (de todos os usuários, porque quem pede é a rotina do sistema).
 * Compõe os papéis de leitura: quem só precisa de um deles depende do papel, não deste port.
 */
public interface PendingOperationsPort extends PendingOperationsInWindowReader, PendingOperationsByIdReader {
}
