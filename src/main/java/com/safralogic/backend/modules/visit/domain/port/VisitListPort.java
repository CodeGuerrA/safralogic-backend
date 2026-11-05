package com.safralogic.backend.modules.visit.domain.port;

import java.time.LocalDate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.visit.domain.entity.Visit;

public interface VisitListPort {
    Page<Visit> findAllByCycleId(Long cycleId, Pageable pageable);

    /**
     * Visitas dos talhões das fazendas do usuário. {@code fieldId}, {@code from} e {@code to} são
     * filtros opcionais (nulos = sem filtro; o período é inclusivo nas duas pontas).
     */
    Page<Visit> findAllByOwner(String userId, Long fieldId, LocalDate from, LocalDate to, Pageable pageable);
}
