package com.safralogic.backend.modules.operation.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.operation.domain.entity.Operation;

/** Papel de quem lê a operação do dono, com a opção de travar a linha para ler-alterar-gravar. */
public interface OperationForUpdateReader extends OperationByOwnerReader {

    /**
     * Como {@link #findByIdAndUserId}, mas trava a linha até o fim da transação de quem chama
     * (SELECT ... FOR UPDATE). Para ler-alterar-gravar: editar, finalizar, reabrir e reagendar não podem
     * gravar a operação inteira a partir de uma leitura que outra requisição já desatualizou. Exige
     * transação aberta no chamador.
     */
    Optional<Operation> findByIdAndUserIdForUpdate(Long id, String userId);
}
