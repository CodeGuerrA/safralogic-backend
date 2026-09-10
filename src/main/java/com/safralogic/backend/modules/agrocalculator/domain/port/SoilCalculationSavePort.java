package com.safralogic.backend.modules.agrocalculator.domain.port;

import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;

public interface SoilCalculationSavePort {

    SoilCalculation save(SoilCalculation calculation);
}
