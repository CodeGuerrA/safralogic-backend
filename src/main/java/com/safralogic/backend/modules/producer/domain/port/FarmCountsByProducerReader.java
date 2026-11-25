package com.safralogic.backend.modules.producer.domain.port;

import java.util.Collection;
import java.util.Map;

/**
 * Papel de quem só precisa saber quantas fazendas ativas cada produtor tem (o totalizador da lista de
 * produtores). A tabela de fazendas é do módulo farm, que implementa esta porta: o produtor não lê a tabela
 * dela. Devolve só os produtores que têm fazenda; quem não aparece no mapa tem zero.
 */
public interface FarmCountsByProducerReader {

    Map<Long, Integer> countActiveByProducerIds(Collection<Long> producerIds);
}
