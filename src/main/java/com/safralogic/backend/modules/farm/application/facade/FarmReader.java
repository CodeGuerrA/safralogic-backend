package com.safralogic.backend.modules.farm.application.facade;

import com.safralogic.backend.modules.farm.domain.entity.Farm;

/** Papel de quem lê uma fazenda pelo id; confere o dono. */
public interface FarmReader {

    Farm findFarmById(Long id, String userId);
}
