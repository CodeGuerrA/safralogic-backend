package com.safralogic.backend.modules.sync.infrastructure.feed;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.model.SyncChangeRow;
import com.safralogic.backend.modules.sync.domain.model.SyncPosition;
import com.safralogic.backend.modules.sync.domain.port.SyncChangeFeedPort;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;

/**
 * Feed por SQL nativo: o @SQLRestriction das entidades esconderia as linhas excluídas, e o delta precisa
 * delas. Mostra, na mesma ordem (data, id), as linhas vivas e mortas do usuário e as lápides das exclusões
 * definitivas. Veja {@link SyncFeedSource} para a regra de posse.
 */
@Component
@Transactional(readOnly = true)
class NativeSyncChangeFeedAdapter implements SyncChangeFeedPort {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public List<SyncChangeRow> fetchAfter(SyncEntity entity, String ownerId, SyncPosition after, int limit) {
        Query query = entityManager.createNativeQuery(sqlFor(entity));
        query.setParameter("owner", ownerId);
        query.setParameter("entity", entity.getPath());
        query.setParameter("afterTs", after.changedAt());
        query.setParameter("afterId", after.id());
        query.setMaxResults(limit);

        List<?> rows = query.getResultList();
        List<SyncChangeRow> result = new ArrayList<>(rows.size());
        for (Object row : rows) {
            Object[] columns = (Object[]) row;
            result.add(new SyncChangeRow(((Number) columns[0]).longValue(), toLocalDateTime(columns[1]),
                    Boolean.TRUE.equals(columns[2])));
        }
        return result;
    }

    static String sqlFor(SyncEntity entity) {
        SyncFeedSource source = SyncFeedSource.of(entity);
        return "SELECT x.id, x.changed_at, x.deleted FROM ("
                + " SELECT t.id AS id, " + source.changedAt() + " AS changed_at, (" + source.deleted() + ") AS deleted"
                + " FROM " + source.from()
                + " WHERE " + source.ownerColumn() + " = :owner" + source.extra()
                + " AND (" + source.changedAt() + ", t.id) > (:afterTs, :afterId)"
                + " UNION ALL"
                + " SELECT k.entity_id AS id, k.deleted_at AS changed_at, TRUE AS deleted"
                + " FROM sync_tombstones k"
                + " WHERE k.entity = :entity AND k.owner_id = :owner"
                + " AND (k.deleted_at, k.entity_id) > (:afterTs, :afterId)"
                + ") x ORDER BY x.changed_at, x.id";
    }

    // O Hibernate 6 devolvia timestamp de SQL nativo como java.sql.Timestamp; o 7 devolve java.time.LocalDateTime.
    // Aceita os dois para o adapter não depender da versão do Hibernate.
    private static LocalDateTime toLocalDateTime(Object value) {
        return switch (value) {
            case LocalDateTime localDateTime -> localDateTime;
            case Timestamp timestamp -> timestamp.toLocalDateTime();
            default -> throw new IllegalStateException("Tipo de data inesperado no feed: " + value.getClass().getName());
        };
    }
}
