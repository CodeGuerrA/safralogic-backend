package com.safralogic.backend.modules.agrocalculator.domain.port;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;

public interface SoilCalculationListPort {

    Page<SoilCalculation> listByField(Long fieldId, Pageable pageable);

    /** Todos os cálculos do talhão, do mais novo ao mais antigo: a exportação não pagina. */
    List<SoilCalculation> listAllByField(Long fieldId);
}
