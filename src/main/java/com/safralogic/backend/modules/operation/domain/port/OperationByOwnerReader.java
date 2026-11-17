package com.safralogic.backend.modules.operation.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.operation.domain.entity.Operation;

/** Papel de quem lê uma operação pelo id, restrita ao usuário dono (todo acesso pontual vindo de requisição). */
public interface OperationByOwnerReader {

    /**
     * Busca uma operação pelo ID, restrita ao usuário dono.
     *
     * @param id     identificador único da operação
     * @param userId usuário dono da fazenda à qual a operação pertence
     * @return {@code Optional} com a operação, ou vazio se não existir OU for de
     *         outro usuário — os dois casos são deliberadamente indistinguíveis
     */
    Optional<Operation> findByIdAndUserId(Long id, String userId);
}
