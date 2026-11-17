package com.safralogic.backend.modules.field.application.facade;

import java.util.List;

/** Papel de quem só precisa dos ids dos talhões do usuário que casam com um texto (hoje, a busca dos relatórios). */
public interface FieldIdSearch {

    /**
     * Ids dos talhões do usuário cuja identificação casa com {@code term}, sem diferenciar maiúsculas nem
     * acentos. O dono é a primeira condição da consulta: talhão de outra pessoa nunca entra.
     */
    List<Long> findOwnedIdsByIdentification(String userId, String term);
}
