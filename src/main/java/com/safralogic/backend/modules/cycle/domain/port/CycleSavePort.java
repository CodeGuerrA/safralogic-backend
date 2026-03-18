package com.safralogic.backend.modules.cycle.domain.port;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

public interface CycleSavePort {
    Cycle save(Cycle cycle);
}
