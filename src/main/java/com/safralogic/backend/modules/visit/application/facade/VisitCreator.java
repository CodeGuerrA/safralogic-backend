package com.safralogic.backend.modules.visit.application.facade;

import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitResult;

/**
 * Papel de quem cria uma visita do usuário (o controlador e as ferramentas do assistente). A implementação confere
 * o dono do talhão e da safra antes de criar: talhão de outra conta responde como inexistente.
 */
public interface VisitCreator {
    CreateVisitResult createVisit(CreateVisitDomainRequest request);
}
