package com.safralogic.backend.modules.sync.api.dto.response;

import java.util.List;
import java.util.Map;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Uma página do que mudou numa entidade, desde o cursor")
public record SyncChangesResponse(
        @Schema(description = "Registros novos ou alterados, no mesmo formato da rota de cada entidade") List<Object> items,
        @Schema(description = "ETag de cada item versionado, por id; mande-o em If-Match na primeira edição offline") Map<Long, String> etags,
        @Schema(description = "Ids excluídos (exclusão lógica ou definitiva)") List<Long> deletedIds,
        @Schema(description = "Cursor opaco para a próxima chamada; guarde-o junto com a página aplicada") String nextCursor,
        @Schema(description = "Há mais páginas: chame de novo com o nextCursor até vir false") boolean hasMore) {
}
