package com.safralogic.backend.modules.cycle.application.facade;

import java.util.List;

/** Papel de quem só precisa dos ids das safras do usuário que casam com um texto (hoje, a busca dos relatórios). */
public interface CycleIdSearch {

    /**
     * Ids das safras do usuário cujo nome casa com {@code term}, sem diferenciar maiúsculas nem acentos. O dono
     * (o do talhão da safra) é a primeira condição da consulta: safra de outra pessoa nunca entra.
     */
    List<Long> findOwnedIdsByName(String userId, String term);
}
