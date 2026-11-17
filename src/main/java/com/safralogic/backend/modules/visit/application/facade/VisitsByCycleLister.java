package com.safralogic.backend.modules.visit.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.visit.domain.entity.Visit;

/** Papel de quem lista, por página, as visitas de uma safra (hoje, o relatório do assistente); confere o dono. */
public interface VisitsByCycleLister {

    Page<Visit> listByCycle(Long cycleId, Pageable pageable, String userId);
}
