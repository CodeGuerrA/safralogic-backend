package com.safralogic.backend.modules.producer.domain.port;

import java.util.Collection;
import java.util.List;

import com.safralogic.backend.modules.producer.domain.dto.response.ProducerRef;

/**
 * Papel de quem só precisa do nome dos produtores ativos de uma lista de ids (a fazenda monta o nome do
 * produtor dela sem associação JPA entre os módulos). Não confere dono: o id vem de uma fazenda que já foi
 * conferida. Devolve o contrato do papel ({@link ProducerRef}), não a entidade do módulo dono.
 */
public interface ProducerByIdsReader {

    List<ProducerRef> findAllByIds(Collection<Long> ids);
}
