package com.safralogic.backend.modules.field.application.facade;

import java.util.List;

import com.safralogic.backend.modules.field.domain.dto.response.FieldResponseDetails;

/** Papel de quem lista os talhões de uma fazenda, pelo nome dela, com os detalhes de resposta. */
public interface FieldDetailsLister {

    /** Os talhões da fazenda de nome dado, só do usuário, com os detalhes de resposta. */
    List<FieldResponseDetails> listFieldDetailsByFarmName(String farmName, String userId);
}
