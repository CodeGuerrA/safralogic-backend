package com.safralogic.backend.modules.producer.domain.port;

import java.util.Collection;
import java.util.List;

import com.safralogic.backend.modules.producer.domain.entity.Producer;

/**
 * Papel de quem só precisa dos produtores ativos de uma lista de ids (a fazenda monta o nome do produtor
 * dela sem associação JPA entre os módulos). Não confere dono: o id vem de uma fazenda que já foi conferida.
 */
public interface ProducerByIdsReader {

    List<Producer> findAllByIds(Collection<Long> ids);
}
