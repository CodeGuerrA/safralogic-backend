package com.safralogic.backend.modules.field.application.service;

import java.util.Collection;
import java.util.List;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.field.domain.dto.response.FieldOwnerSummary;
import com.safralogic.backend.modules.field.domain.port.FieldListPort;

import lombok.RequiredArgsConstructor;

/** Resolve talhão, fazenda e dono de uma lista de ids, para rotina do sistema (nunca para requisição de pessoa). */
@Service
@RequiredArgsConstructor
public class ListFieldOwnerSummariesService {

    private final FieldListPort listPort;

    public List<FieldOwnerSummary> byUser(String userId) {
        return listPort.findOwnerSummariesByUser(userId);
    }

    public List<FieldOwnerSummary> execute(Collection<Long> fieldIds) {
        return listPort.findOwnerSummariesByIds(fieldIds);
    }
}
