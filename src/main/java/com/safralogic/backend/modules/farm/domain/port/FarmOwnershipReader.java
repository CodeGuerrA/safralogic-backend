package com.safralogic.backend.modules.farm.domain.port;

/** Papel de quem só confere se uma fazenda ativa é do usuário (fazenda de outra pessoa e fazenda que não existe dão o mesmo "não"). */
public interface FarmOwnershipReader {

    boolean isFarmOwnedBy(Long farmId, String userId);
}
