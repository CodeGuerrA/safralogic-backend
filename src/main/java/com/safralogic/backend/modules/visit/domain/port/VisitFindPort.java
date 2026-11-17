package com.safralogic.backend.modules.visit.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.visit.domain.entity.Visit;

public interface VisitFindPort extends CycleOpenVisitsChecker, VisitByClientRequestReader {
    Optional<Visit> findById(Long id);
}
