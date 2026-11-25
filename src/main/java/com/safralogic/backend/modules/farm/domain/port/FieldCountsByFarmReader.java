package com.safralogic.backend.modules.farm.domain.port;

import java.util.Collection;
import java.util.Map;

/**
 * Papel de quem só precisa saber quantos talhões ativos cada fazenda tem (o totalizador da lista de
 * fazendas). A tabela de talhões é do módulo field, que implementa esta porta: a fazenda não lê a tabela
 * dele. Devolve só as fazendas que têm talhão; quem não aparece no mapa tem zero.
 */
public interface FieldCountsByFarmReader {

    Map<Long, Integer> countActiveByFarmIds(Collection<Long> farmIds);
}
