package com.safralogic.backend.modules.alert.api.controller;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.safralogic.backend.modules.alert.api.dto.response.AlertResponse;
import com.safralogic.backend.modules.alert.api.dto.response.MarkAllReadResponse;
import com.safralogic.backend.modules.alert.api.dto.response.UnreadCountResponse;
import com.safralogic.backend.modules.alert.api.mapper.AlertApiMapper;
import com.safralogic.backend.modules.alert.application.facade.AlertModuleFacade;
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
@RequestMapping("/api/v1/alerts")
@RequiredArgsConstructor
@Tag(name = "Alerts", description = "Alertas e lembretes do usuário: operação atrasada, risco climático e laudo de solo vencido")
public class AlertController {

    private final AlertModuleFacade facade;
    private final AlertApiMapper mapper;

    @GetMapping
    @Operation(summary = "Listar alertas do usuário", description = """
            Paginado, 20 por página. Os não lidos vêm primeiro; dentro de cada grupo, os mais recentes.
            Por padrão só os abertos; com `includeResolved=true`, também os que já se resolveram (histórico).
            Antes de listar, tira dos abertos o alerta cuja operação foi finalizada, excluída ou reagendada.
            """)
    @ApiResponse(responseCode = "200", description = "Página de alertas")
    public Page<AlertResponse> list(
            @Parameter(description = "Incluir os já resolvidos (histórico)") @RequestParam(defaultValue = "false") boolean includeResolved,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable,
            @AuthenticationPrincipal Jwt jwt) {
        log.debug("context=AlertController, action=list, includeResolved={}", includeResolved);
        return facade.list(jwt.getSubject(), includeResolved, pageable).map(mapper::toResponse);
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Contar alertas não lidos", description = "Abertos e ainda não lidos: o número do sino. Leitura barata, própria para consulta periódica.")
    @ApiResponse(responseCode = "200", description = "Contagem")
    public UnreadCountResponse unreadCount(@AuthenticationPrincipal Jwt jwt) {
        return new UnreadCountResponse(facade.countUnread(jwt.getSubject()));
    }

    @PutMapping("/{id}/read")
    @Operation(summary = "Marcar alerta como lido", description = "Idempotente: marcar de novo devolve o alerta como está.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Alerta lido", content = @Content(schema = @Schema(implementation = AlertResponse.class))),
            @ApiResponse(responseCode = "404", description = "Alerta não existe ou é de outro usuário", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<AlertResponse> markRead(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(mapper.toResponse(facade.markRead(id, jwt.getSubject())));
    }

    @PutMapping("/read-all")
    @Operation(summary = "Marcar todos os alertas como lidos", description = "Marca os não lidos do usuário e devolve quantos mudaram (zero é resposta válida).")
    @ApiResponse(responseCode = "200", description = "Quantidade marcada")
    public MarkAllReadResponse markAllRead(@AuthenticationPrincipal Jwt jwt) {
        return new MarkAllReadResponse(facade.markAllRead(jwt.getSubject()));
    }
}
