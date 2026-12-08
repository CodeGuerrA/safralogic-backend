package com.safralogic.backend.modules.ai.api.controller;

import java.util.UUID;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.safralogic.backend.modules.ai.api.dto.request.ConfirmActionRequest;
import com.safralogic.backend.modules.ai.api.dto.response.ActionOutcomeResponse;
import com.safralogic.backend.modules.ai.application.service.PendingActionService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import lombok.RequiredArgsConstructor;

/**
 * O clique da pessoa nas ações que o assistente propôs. O cliente manda o id no caminho: o que será
 * gravado já está guardado no servidor, e o dono vem do token. Ação inexistente, vencida, já usada ou de
 * outra pessoa responde 404 igual. O único dado que o confirmar aceita no corpo é o que o cartão pede para
 * digitar (o CPF/CNPJ do cadastro de produtor), que assim não passa pelo modelo.
 */
@RestController
@RequestMapping("/api/v1/ai/actions")
@RequiredArgsConstructor
public class AiActionController {

    private final PendingActionService pendingActionService;

    @Operation(summary = "Confirma a ação proposta pelo assistente e grava", description = "Sem corpo quando o cartão "
            + "não pede nada. Com requiredInput = DOCUMENT, mande {\"document\": \"...\"} com o CPF ou CNPJ digitado no cartão.")
    @ApiResponse(responseCode = "400", description = "O cartão pede o documento e ele faltou ou é inválido "
            + "(code INVALID_DOCUMENT); nada foi gravado e a ação continua esperando")
    @ApiResponse(responseCode = "404", description = "Ação inexistente, vencida, já usada ou de outra pessoa")
    @PostMapping("/{id}/confirm")
    public ActionOutcomeResponse confirm(@PathVariable UUID id,
            @RequestBody(required = false) ConfirmActionRequest body, @AuthenticationPrincipal Jwt jwt) {
        return ActionOutcomeResponse.from(
                pendingActionService.confirm(id, jwt.getSubject(), ConfirmActionRequest.toInput(body)));
    }

    @Operation(summary = "Cancela a ação proposta pelo assistente; nada é gravado")
    @ApiResponse(responseCode = "404", description = "Ação inexistente, vencida, já usada ou de outra pessoa")
    @PostMapping("/{id}/cancel")
    public ActionOutcomeResponse cancel(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return ActionOutcomeResponse.from(pendingActionService.cancel(id, jwt.getSubject()));
    }

    @Operation(summary = "Desfaz a última edição ou remarcação gravada pelo assistente")
    @ApiResponse(responseCode = "404", description = "Ação inexistente, vencida, já usada ou de outra pessoa")
    @PostMapping("/{id}/undo")
    public ActionOutcomeResponse undo(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return ActionOutcomeResponse.from(pendingActionService.undo(id, jwt.getSubject()));
    }
}
