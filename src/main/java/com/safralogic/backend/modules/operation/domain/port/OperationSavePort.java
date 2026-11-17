package com.safralogic.backend.modules.operation.domain.port;

/**
 * Port de escrita para operações.
 * Abstrai a persistência do domínio, evitando acoplamento direto com JPA. Compõe os papéis de escrita:
 * quem só precisa de um deles depende do papel, não deste port.
 */
public interface OperationSavePort extends OperationSaver, OperationBatchSaver {
}
