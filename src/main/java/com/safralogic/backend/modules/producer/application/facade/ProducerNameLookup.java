package com.safralogic.backend.modules.producer.application.facade;

import java.util.List;

import com.safralogic.backend.modules.producer.domain.entity.Producer;

/** Papel de quem acha o produtor do usuário pelo nome digitado (hoje, o assistente). */
public interface ProducerNameLookup {

    /** Produtores do usuário cujo nome contém o texto (busca parcial). */
    List<Producer> findProducersByName(String userId, String name);

    /** Até {@code max} produtores do usuário, para oferecer como escolha quando o nome não bate com nenhum. */
    List<Producer> listProducers(String userId, int max);
}
