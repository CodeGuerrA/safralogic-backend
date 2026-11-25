package com.safralogic.backend.modules.farm.domain.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.safralogic.backend.modules.farm.domain.entity.Farm;

/**
 * PORT DE LEITURA: Define o contrato para buscar uma fazenda por ID.
 * Implementado por
 * {@link com.safralogic.backend.modules.farm.infrastructure.repository.adapter.FarmQueryAdapter}.
 * Retorna apenas fazendas ativas — o filtro é aplicado via @SQLRestriction.
 */
public interface FarmFindPort {

    /**
     * Busca uma fazenda pelo ID.
     * Retorna vazio se a fazenda não existir ou estiver inativa.
     *
     * @param id identificador da fazenda
     * @return Optional com a fazenda, ou vazio
     */
    Optional<Farm> findById(Long id, String userId);

    /** Como {@link #findById}, mas com a quantidade de talhões preenchida: só para quem devolve a fazenda na resposta. */
    Optional<Farm> findByIdWithFieldCount(Long id, String userId);

    /** Reenvio do app: a fazenda que ESTE usuário criou com este clientRequestId (nunca só pelo UUID). */
    Optional<Farm> findByUserIdAndClientRequestId(String userId, UUID clientRequestId);

    /** Sem a quantidade de talhões: serve a quem só carrega as fazendas para agir sobre elas. */
    List<Farm> findByProducerId(Long producerId, String userId);

    List<Farm> findByName(String name, String userId);
}
