package com.safralogic.backend.modules.user.api.controller;

import java.time.Instant;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.safralogic.backend.modules.user.api.dto.response.WipeStatusResponse;
import com.safralogic.backend.modules.user.application.service.user.RemoteWipeService;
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
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Remote wipe", description = "Limpeza remota de aparelho perdido")
public class RemoteWipeController {

        private final RemoteWipeService remoteWipeService;

        @PostMapping("/users/{id}/remote-wipe")
        @PreAuthorize("@userAccess.isSelf(#id, authentication)") // só a própria conta: nem o papel DEV aciona
        @Operation(summary = "Pedir limpeza remota do aparelho", description = "O próprio dono da conta marca a limpeza: o app a recebe na próxima conexão (GET /sync/wipe-status) e apaga os dados locais. As sessões do usuário no Keycloak, inclusive as offline do app, são revogadas. Quem acionou fica no log de auditoria, sem dado pessoal.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Pedido gravado", content = @Content(schema = @Schema(implementation = WipeStatusResponse.class))),
                        @ApiResponse(responseCode = "403", description = "O id da rota não é o do usuário autenticado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Usuário não encontrado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<WipeStatusResponse> requestWipe(
                        @Parameter(description = "ID do usuário (o mesmo do token)", required = true) @PathVariable String id) {

                Instant requestedAt = remoteWipeService.request(id);
                return ResponseEntity.ok(new WipeStatusResponse(true, requestedAt));
        }

        @GetMapping("/sync/wipe-status")
        @Operation(summary = "Há pedido de limpeza remota?", description = "Diz se o usuário autenticado tem pedido de limpeza mais novo que o instante informado em since (o do último envio ou limpeza do aparelho). Sem since, qualquer pedido conta.")
        @ApiResponse(responseCode = "200", description = "Estado do pedido", content = @Content(schema = @Schema(implementation = WipeStatusResponse.class)))
        public ResponseEntity<WipeStatusResponse> wipeStatus(
                        @Parameter(description = "Instante ISO-8601 do último envio ou limpeza do aparelho") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant since,
                        @AuthenticationPrincipal Jwt jwt) {

                RemoteWipeService.Status status = remoteWipeService.status(jwt.getSubject(), since);
                return ResponseEntity.ok(new WipeStatusResponse(status.wipeRequested(), status.requestedAt()));
        }
}
