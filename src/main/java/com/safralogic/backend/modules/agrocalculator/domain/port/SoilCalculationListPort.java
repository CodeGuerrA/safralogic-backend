package com.safralogic.backend.modules.agrocalculator.domain.port;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;

public interface SoilCalculationListPort {

    Page<SoilCalculation> listByField(Long fieldId, Pageable pageable);
}
