package com.safralogic.backend.modules.user.api.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.safralogic.backend.modules.user.api.dto.response.RemoteWipeResponse;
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

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Remote wipe", description = "Limpeza remota de aparelho perdido")
public class RemoteWipeController {

        private final RemoteWipeService remoteWipeService;

        @PostMapping("/users/{id}/remote-wipe")
        @PreAuthorize("@userAccess.isSelf(#id, authentication)") // só a própria conta: nem o papel DEV aciona
        @Operation(summary = "Pedir limpeza remota do aparelho", description = "O próprio dono da conta marca a limpeza. O refresh token emitido antes do pedido passa a ser recusado em /auth/refresh-token com 401 e code REMOTE_WIPE_REQUESTED, e o app apaga os dados locais. As sessões do usuário no Keycloak, inclusive as offline, são revogadas; sessionsRevoked diz se o Keycloak confirmou (se for false, o refresh antigo continua recusado pela comparação com o pedido). Repetir o pedido é seguro. Quem acionou fica no log de auditoria, sem dado pessoal.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Pedido gravado", content = @Content(schema = @Schema(implementation = RemoteWipeResponse.class))),
                        @ApiResponse(responseCode = "403", description = "O id da rota não é o do usuário autenticado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Usuário não encontrado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<RemoteWipeResponse> requestWipe(
                        @Parameter(description = "ID do usuário (o mesmo do token)", required = true) @PathVariable String id) {

                RemoteWipeService.Result result = remoteWipeService.request(id);
                return ResponseEntity.ok(new RemoteWipeResponse(result.requestedAt(), result.sessionsRevoked()));
        }
}
