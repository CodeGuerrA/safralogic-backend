package com.safralogic.backend.modules.agrocalculator.domain.port;

import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

public interface SoilCalculationListPort {

    PageResult<SoilCalculation> listByField(Long fieldId, PageQuery pageQuery);

    /** Todos os cálculos do talhão, do mais novo ao mais antigo: a exportação não pagina. */
    List<SoilCalculation> listAllByField(Long fieldId);
}
