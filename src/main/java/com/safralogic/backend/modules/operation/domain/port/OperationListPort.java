package com.safralogic.backend.modules.operation.domain.port;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponseDetails;
import com.safralogic.backend.modules.operation.domain.entity.Operation;

public interface OperationListPort {
    Page<Operation> listByUserId(String userId, Pageable pageable);

    Page<Operation> listByCycleId(Long cycleId, Pageable pageable);

    List<Operation> listByUserIdAndMonth(String userId, int month, int year);

    List<OperationResponseDetails> listDetailsByFieldNameAndUserId(String fieldName, String userId);

    List<OperationResponseDetails> listScheduledDetailsByUserId(String userId);

    List<OperationResponseDetails> listPendingDetailsByFieldName(String fieldName, String userId);
}
