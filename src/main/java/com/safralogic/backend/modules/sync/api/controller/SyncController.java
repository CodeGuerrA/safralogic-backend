package com.safralogic.backend.modules.sync.api.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.safralogic.backend.modules.sync.api.dto.response.SyncChangesResponse;
import com.safralogic.backend.modules.sync.application.exception.SyncBusinessException;
import com.safralogic.backend.modules.sync.application.facade.SyncModuleFacade;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.enums.SyncErrorCode;
import com.safralogic.backend.modules.sync.domain.model.SyncChanges;
import com.safralogic.backend.shared.exception.dto.AdvancedErrorResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/api/v1/sync")
@RequiredArgsConstructor
@Tag(name = "Sync", description = "Mudanças por entidade para o aplicativo funcionar sem sinal")
public class SyncController {

    private final SyncModuleFacade facade;

    @GetMapping("/changes/{entity}")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Mudanças de uma entidade desde o cursor", description = """
            Devolve, em ordem de alteração, o que foi criado, alterado ou excluído na entidade e é do usuário logado.
            Sem `cursor` é a carga inicial. Entidades, de pai para filho: library, producers, farms, fields,
            cycles, operations, visits, soil-analyses, soil-analysis-layers, soil-calculations, reports.
            O app aplica por upsert (o servidor devolve de novo, de propósito, o que mudou nos últimos 5 minutos).
            `limit` padrão 200, máximo 500. 400: cursor ou limit inválido. 410: cursor emitido há mais de 180 dias;
            refaça a carga daquela entidade sem cursor.""")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Página de mudanças"),
            @ApiResponse(responseCode = "400", description = "Cursor ou limit inválido", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Entidade desconhecida", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
            @ApiResponse(responseCode = "410", description = "Cursor velho demais", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public SyncChangesResponse changes(
            @Parameter(description = "Entidade", example = "operations") @PathVariable String entity,
            @Parameter(description = "Cursor da última página aplicada") @RequestParam(required = false) String cursor,
            @Parameter(description = "Tamanho da página (1 a 500, padrão 200)") @RequestParam(required = false) String limit,
            @AuthenticationPrincipal Jwt jwt) {
        SyncEntity syncEntity = SyncEntity.fromPath(entity).orElseThrow(
                () -> new SyncBusinessException(SyncErrorCode.SYNC_ENTITY_UNKNOWN, "Entidade desconhecida"));
        SyncChanges changes = facade.changes(syncEntity, jwt.getSubject(), cursor, parseLimit(limit));
        return new SyncChangesResponse(changes.items(), changes.etags(), changes.deletedIds(), changes.nextCursor(), changes.hasMore());
    }

    // O limit chega como texto para o erro de formato sair como o 400 do módulo, e não o genérico do Spring.
    private static Integer parseLimit(String limit) {
        if (limit == null || limit.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(limit.trim());
        } catch (NumberFormatException e) {
            throw new SyncBusinessException(SyncErrorCode.SYNC_LIMIT_INVALID, "limit não numérico");
        }
    }
}
