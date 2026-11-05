package com.safralogic.backend.modules.sync.domain.port;

import java.util.List;

import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.model.SyncChangeRow;
import com.safralogic.backend.modules.sync.domain.model.SyncPosition;

public interface SyncChangeFeedPort {

    /**
     * Linhas do dono depois da posição, em ordem (data, id), no máximo {@code limit}. Traz as exclusões
     * (lógicas e definitivas) misturadas na mesma ordem. Só devolve o que é do {@code ownerId}.
     */
    List<SyncChangeRow> fetchAfter(SyncEntity entity, String ownerId, SyncPosition after, int limit);
}
