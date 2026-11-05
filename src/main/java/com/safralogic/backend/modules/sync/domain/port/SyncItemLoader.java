package com.safralogic.backend.modules.sync.domain.port;

import java.util.Collection;
import java.util.Map;

import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;

/**
 * Hidrata ids em respostas da API atual (o mesmo DTO que a rota de cada módulo devolve). Os ids chegam
 * do feed, que já filtrou pelo dono; o loader não decide posse.
 */
public interface SyncItemLoader {

    SyncEntity entity();

    /** Id para resposta; id que sumiu entre o feed e a leitura (excluído agora) simplesmente não vem. */
    Map<Long, Object> load(Collection<Long> ids);
}
