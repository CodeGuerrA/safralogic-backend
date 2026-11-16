package com.safralogic.backend.modules.reports.api.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.safralogic.backend.modules.reports.api.dto.ReportEmailDraftResponse;
import com.safralogic.backend.modules.reports.api.dto.ReportEmailPreviewResponse;
import com.safralogic.backend.modules.reports.api.dto.ReportEmailRequest;
import com.safralogic.backend.modules.reports.api.dto.ReportEmailSentResponse;
import com.safralogic.backend.modules.reports.application.facade.ReportModuleFacade;
import com.safralogic.backend.modules.reports.application.service.ReportEmailService.Sender;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/reports/{id}/email")
@RequiredArgsConstructor
public class ReportEmailController {

    private final ReportModuleFacade reportFacade;

    @GetMapping
    @Operation(summary = "Destinatário e anexo do e-mail do relatório", description = "Devolve o produtor dono do relatório (o único destinatário possível) e o PDF que segue anexado.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Destinatário e anexo"),
            @ApiResponse(responseCode = "400", description = "Produtor sem e-mail cadastrado (code PRODUCER_EMAIL_MISSING)"),
            @ApiResponse(responseCode = "404", description = "Relatório, fazenda ou produtor não encontrado para este usuário"),
            @ApiResponse(responseCode = "409", description = "Relatório ainda em geração ou falhou")
    })
    public ResponseEntity<ReportEmailDraftResponse> draft(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(ReportEmailDraftResponse.from(reportFacade.emailDraft(id, jwt.getSubject())));
    }

    @PostMapping("/preview")
    @Operation(summary = "Prévia do e-mail", description = "O e-mail como o produtor vai receber: o mesmo HTML e texto do envio. Não envia nada.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "HTML e texto renderizados"),
            @ApiResponse(responseCode = "400", description = "Assunto ou mensagem inválidos, ou produtor sem e-mail"),
            @ApiResponse(responseCode = "404", description = "Relatório, fazenda ou produtor não encontrado para este usuário")
    })
    public ResponseEntity<ReportEmailPreviewResponse> preview(@PathVariable Long id,
            @Valid @RequestBody ReportEmailRequest request, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(ReportEmailPreviewResponse.from(reportFacade.previewEmail(id, request.subject(),
                request.message(), sender(jwt), jwt.getSubject())));
    }

    @PostMapping
    @Operation(summary = "Enviar o relatório ao produtor por e-mail", description = "Envia ao e-mail cadastrado do produtor dono do relatório, com o PDF anexado. O destinatário não é parâmetro. "
            + "O técnico logado vai no Reply-To; o remetente (From) é o do sistema. Limite de envios por minuto, por IP.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "E-mail enviado; devolve o destinatário"),
            @ApiResponse(responseCode = "400", description = "Assunto ou mensagem inválidos, ou produtor sem e-mail (code PRODUCER_EMAIL_MISSING)"),
            @ApiResponse(responseCode = "404", description = "Relatório, fazenda ou produtor não encontrado para este usuário"),
            @ApiResponse(responseCode = "409", description = "Relatório ainda em geração (REPORT_NOT_READY) ou falhou (REPORT_FAILED)"),
            @ApiResponse(responseCode = "429", description = "Muitos envios em pouco tempo"),
            @ApiResponse(responseCode = "500", description = "O servidor de e-mail recusou o envio após as tentativas")
    })
    public ResponseEntity<ReportEmailSentResponse> send(@PathVariable Long id,
            @Valid @RequestBody ReportEmailRequest request, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(ReportEmailSentResponse.from(reportFacade.sendEmail(id, request.subject(),
                request.message(), sender(jwt), jwt.getSubject())));
    }

    private static Sender sender(Jwt jwt) {
        return new Sender(JwtDisplayName.of(jwt), jwt.getClaimAsString("email"));
    }
}
