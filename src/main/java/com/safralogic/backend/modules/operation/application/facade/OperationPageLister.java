package com.safralogic.backend.modules.operation.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.operation.domain.entity.Operation;

/** Papel de quem lista, por página, as operações de um talhão ou de uma safra (hoje, o relatório); confere o dono. */
public interface OperationPageLister {

    Page<Operation> listOperationsByField(Long fieldId, String userId, Pageable pageable);

    Page<Operation> listByCycle(Long cycleId, Pageable pageable, String userId);
}
