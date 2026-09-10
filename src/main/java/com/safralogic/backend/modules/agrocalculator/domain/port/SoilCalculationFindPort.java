package com.safralogic.backend.modules.agrocalculator.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;

public interface SoilCalculationFindPort {

    Optional<SoilCalculation> findById(Long id);
}
