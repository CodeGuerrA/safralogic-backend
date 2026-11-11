package com.safralogic.backend.modules.visit.domain.port;

import java.time.LocalDate;

import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

public interface VisitListPort {
    PageResult<Visit> findAllByCycleId(Long cycleId, PageQuery pageQuery);

    /**
     * Visitas dos talhões das fazendas do usuário. {@code fieldId}, {@code from} e {@code to} são
     * filtros opcionais (nulos = sem filtro; o período é inclusivo nas duas pontas).
     */
    PageResult<Visit> findAllByOwner(String userId, Long fieldId, LocalDate from, LocalDate to, PageQuery pageQuery);
}
