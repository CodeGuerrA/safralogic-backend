package com.safralogic.backend.modules.visit.domain.port;

import com.safralogic.backend.modules.visit.domain.entity.Visit;

public interface VisitSavePort {
    Visit save(Visit visit);
}
