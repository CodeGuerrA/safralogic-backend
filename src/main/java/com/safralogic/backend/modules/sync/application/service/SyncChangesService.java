package com.safralogic.backend.modules.sync.application.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.sync.application.exception.SyncBusinessException;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.enums.SyncErrorCode;
import com.safralogic.backend.modules.sync.domain.model.SyncChangeRow;
import com.safralogic.backend.modules.sync.domain.model.SyncChanges;
import com.safralogic.backend.modules.sync.domain.model.SyncCursor;
import com.safralogic.backend.modules.sync.domain.model.SyncPosition;
import com.safralogic.backend.modules.sync.domain.port.SyncChangeFeedPort;
import com.safralogic.backend.modules.sync.domain.port.SyncItemLoader;

import com.safralogic.backend.shared.sync.ETags;
import com.safralogic.backend.shared.sync.Versioned;

import lombok.extern.slf4j.Slf4j;

/**
 * Feed de mudanças por entidade. O servidor manda o que mudou depois do cursor, em ordem (data, id), e
 * o app só aplica por upsert.
 *
 * <p>Janela de 5 minutos: a data da linha nasce antes do commit, então uma transação lenta pode gravar
 * uma linha "atrás" do cursor. Ao fim da leitura o cursor nunca passa de (agora - 5 min), e o app
 * recebe de novo, de forma inofensiva, o que mudou nesse intervalo.
 */
@Slf4j
@Service
public class SyncChangesService {

    public static final int DEFAULT_LIMIT = 200;
    public static final int MAX_LIMIT = 500;
    public static final Duration WINDOW = Duration.ofMinutes(5);
    public static final Duration TOMBSTONE_RETENTION = Duration.ofDays(180);

    /** Antes de qualquer data real e de qualquer id: tudo o que existe vem depois. */
    private static final SyncPosition START = new SyncPosition(LocalDateTime.of(1969, 12, 31, 0, 0), 0L);
    private static final Comparator<SyncPosition> ORDER = Comparator.comparing(SyncPosition::changedAt)
            .thenComparingLong(SyncPosition::id);

    private final SyncChangeFeedPort feedPort;
    private final SyncCursorCodec codec;
    private final Clock clock;
    private final Map<SyncEntity, SyncItemLoader> loaders = new EnumMap<>(SyncEntity.class);

    public SyncChangesService(SyncChangeFeedPort feedPort, SyncCursorCodec codec, Clock clock,
            List<SyncItemLoader> itemLoaders) {
        this.feedPort = feedPort;
        this.codec = codec;
        this.clock = clock;
        itemLoaders.forEach(loader -> loaders.put(loader.entity(), loader));
        for (SyncEntity entity : SyncEntity.values()) {
            if (!loaders.containsKey(entity)) {
                throw new IllegalStateException("Sem loader de sincronização para " + entity);
            }
        }
    }

    public SyncChanges changes(SyncEntity entity, String ownerId, String cursorText, Integer requestedLimit) {
        int limit = resolveLimit(requestedLimit);
        LocalDateTime now = LocalDateTime.now(clock);

        SyncPosition after = START;
        if (cursorText != null && !cursorText.isBlank()) {
            SyncCursor cursor = codec.decode(cursorText, entity);
            if (cursor.issuedAt().isBefore(now.minus(TOMBSTONE_RETENTION))) {
                // A lápide de uma exclusão feita depois dele pode já ter sido apagada: só a carga inteira resolve.
                throw new SyncBusinessException(SyncErrorCode.SYNC_CURSOR_EXPIRED,
                        "Cursor emitido há mais de " + TOMBSTONE_RETENTION.toDays() + " dias");
            }
            after = cursor.position();
        }

        // Uma linha a mais que o limite só para saber se há próxima página.
        List<SyncChangeRow> fetched = feedPort.fetchAfter(entity, ownerId, after, limit + 1);
        boolean hasMore = fetched.size() > limit;
        List<SyncChangeRow> page = hasMore ? fetched.subList(0, limit) : fetched;

        List<Long> deletedIds = new ArrayList<>();
        List<Long> liveIds = new ArrayList<>();
        for (SyncChangeRow row : page) {
            (row.deleted() ? deletedIds : liveIds).add(row.id());
        }
        Map<Long, Object> loaded = liveIds.isEmpty() ? Map.of() : loaders.get(entity).load(liveIds);
        List<Object> items = new ArrayList<>(liveIds.size());
        // O app guarda o ETag para mandar If-Match na primeira edição; sem ele o 412 nunca atua.
        Map<Long, String> etags = new LinkedHashMap<>();
        for (Long id : liveIds) {
            Object item = loaded.get(id); // sumiu entre o feed e a leitura: volta como exclusão na próxima
            if (item != null) {
                items.add(item);
                if (item instanceof Versioned versioned) {
                    ETags.of(versioned.createdAt(), versioned.updatedAt()).ifPresent(tag -> etags.put(id, tag));
                }
            }
        }

        SyncPosition last = page.isEmpty() ? after : page.get(page.size() - 1).position();
        SyncPosition next = hasMore ? last : withWindow(last, after, now);
        String nextCursor = codec.encode(entity, new SyncCursor(next, now));
        log.info("context=SyncChangesService, action=changes, entity={}, items={}, deleted={}, hasMore={}",
                entity, items.size(), deletedIds.size(), hasMore);
        return new SyncChanges(items, etags, deletedIds, nextCursor, hasMore);
    }

    /** Fim da leitura: o cursor não passa de (agora - 5 min) nem anda para trás do que o app já tinha. */
    private static SyncPosition withWindow(SyncPosition last, SyncPosition after, LocalDateTime now) {
        SyncPosition ceiling = new SyncPosition(now.minus(WINDOW), 0L);
        SyncPosition bounded = ORDER.compare(last, ceiling) <= 0 ? last : ceiling;
        return ORDER.compare(bounded, after) >= 0 ? bounded : after;
    }

    private static int resolveLimit(Integer requested) {
        if (requested == null) {
            return DEFAULT_LIMIT;
        }
        if (requested < 1) {
            throw new SyncBusinessException(SyncErrorCode.SYNC_LIMIT_INVALID, "limit menor que 1: " + requested);
        }
        return Math.min(requested, MAX_LIMIT);
    }
}
