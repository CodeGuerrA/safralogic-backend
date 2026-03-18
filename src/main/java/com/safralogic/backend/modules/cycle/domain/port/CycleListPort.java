package com.safralogic.backend.modules.cycle.domain.port;

import java.util.List;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

public interface CycleListPort {
    List<Cycle> findAllByFieldId(Long fieldId);
}
