package com.safralogic.backend.modules.farm.application.facade;

import java.util.List;

import com.safralogic.backend.modules.farm.domain.dto.response.FarmResponseDetails;

/** Papel de quem lista as fazendas do usuário com os detalhes de resposta. */
public interface FarmDetailsLister {

    /** As fazendas ativas do usuário, com os detalhes de resposta (inclui a contagem de talhões). */
    List<FarmResponseDetails> listFarmDetails(String userId);
}
