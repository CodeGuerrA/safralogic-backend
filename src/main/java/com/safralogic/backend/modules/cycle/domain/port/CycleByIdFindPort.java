package com.safralogic.backend.modules.cycle.domain.port;

import java.util.Optional;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

/** Papel de quem só lê a safra pelo id. */
public interface CycleByIdFindPort {

    Optional<Cycle> findById(Long id);
}
