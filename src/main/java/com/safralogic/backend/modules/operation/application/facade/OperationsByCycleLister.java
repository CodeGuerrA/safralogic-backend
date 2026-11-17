package com.safralogic.backend.modules.operation.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.operation.domain.entity.Operation;

/** Papel de quem lista, por página, as operações de uma safra (hoje, o relatório do assistente); confere o dono. */
public interface OperationsByCycleLister {

    Page<Operation> listByCycle(Long cycleId, Pageable pageable, String userId);
}
