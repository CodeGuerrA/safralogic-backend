package com.safralogic.backend.modules.producer.application.facade;

import java.util.List;

import com.safralogic.backend.modules.producer.domain.dto.response.ProducerResponseDetails;

/** Papel de quem lista os produtores do usuário com os detalhes de resposta. */
public interface ProducerDetailsLister {

    /** Os produtores ativos do usuário, com os detalhes de resposta. */
    List<ProducerResponseDetails> listProducerDetails(String userId);
}
