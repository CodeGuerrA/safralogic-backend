package com.safralogic.backend.modules.visit.domain.port;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.visit.domain.entity.Visit;

public interface VisitListPort {
    Page<Visit> findAllByFieldId(Long fieldId, Pageable pageable);
    Page<Visit> findAllByCycleId(Long cycleId, Pageable pageable);
}
