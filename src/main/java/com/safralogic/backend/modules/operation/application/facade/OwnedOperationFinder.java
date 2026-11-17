package com.safralogic.backend.modules.operation.application.facade;

import com.safralogic.backend.modules.operation.domain.entity.Operation;

/** Papel de quem confere o dono de uma operação e a lê pelo id (404 se for de outra conta). */
public interface OwnedOperationFinder {

    Operation findOperationById(Long id, String userId);
}
