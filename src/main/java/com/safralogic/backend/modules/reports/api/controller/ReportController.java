package com.safralogic.backend.modules.reports.api.controller;

import java.net.URI;
import java.util.List;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;

import jakarta.validation.Valid;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.safralogic.backend.modules.reports.api.dto.ReportRequestDTO;
import com.safralogic.backend.modules.reports.api.dto.ReportResponseDTO;
import com.safralogic.backend.modules.reports.application.facade.ReportModuleFacade;
import com.safralogic.backend.modules.reports.domain.dto.ReportView;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportModuleFacade reportFacade;

    @PostMapping("/generate")
    @Operation(summary = "Pedir relatório", description = "Confere o acesso, registra o pedido e responde na hora (202), sem esperar o PDF. "
            + "O PDF é montado em segundo plano; acompanhe pelo endereço do cabeçalho Location (GET /reports/{id}) até status READY e então baixe por /reports/{id}/pdf.")
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "Pedido aceito; status GENERATING (ou FAILED com SYSTEM_BUSY se a fila estiver cheia). Reenvio com o mesmo clientRequestId devolve o pedido existente."),
            @ApiResponse(responseCode = "400", description = "Talhão fora da fazenda ou ciclo de outro talhão"),
            @ApiResponse(responseCode = "404", description = "Fazenda não encontrada para este usuário"),
            @ApiResponse(responseCode = "409", description = "clientRequestId já usado em outro talhão")
    })
    public ResponseEntity<ReportResponseDTO> generateReport(
            @Valid @RequestBody ReportRequestDTO request,
            @AuthenticationPrincipal Jwt jwt) {
        ReportView report = reportFacade.request(request.toDomainRequest(), jwt.getSubject(), JwtDisplayName.of(jwt));

        // 202 e não 201: o recurso existe, mas o PDF ainda não (RFC 9110, 15.3.3). O Location aponta para a
        // situação do pedido, que a tela consulta até ficar pronto.
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/reports/{id}").buildAndExpand(report.id()).toUri();
        return ResponseEntity.accepted().location(location).body(ReportResponseDTO.from(report));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Situação de um relatório", description = "Devolve o relatório com o status: GENERATING, READY ou FAILED (com failureCode). Relatório de outro usuário não é encontrado.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Relatório encontrado"),
            @ApiResponse(responseCode = "404", description = "Relatório não encontrado para este usuário")
    })
    public ResponseEntity<ReportResponseDTO> getReport(
            @Parameter(description = "ID do relatório") @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        return reportFacade.findOwned(id, jwt.getSubject())
                .map(report -> ResponseEntity.ok(ReportResponseDTO.from(report)))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping
    @Operation(summary = "Histórico de relatórios", description = "Lista os relatórios gerados pelo usuário autenticado, do mais recente para o mais antigo.")
    public ResponseEntity<List<ReportResponseDTO>> listReports(@AuthenticationPrincipal Jwt jwt) {
        List<ReportResponseDTO> reports = reportFacade.listOwned(jwt.getSubject()).stream()
                .map(ReportResponseDTO::from)
                .toList();

        return ResponseEntity.ok(reports);
    }

    @GetMapping("/paged")
    @Operation(summary = "Histórico de relatórios paginado", description = "Página do histórico do usuário autenticado, 20 por página, do mais recente para o mais antigo. Rota nova, feita para o app: GET /reports segue devolvendo a lista inteira para o web. O parâmetro q (opcional, até " + ReportModuleFacade.MAX_SEARCH_LENGTH + " caracteres) filtra por nome do arquivo, identificação do talhão ou nome da safra, sem diferenciar maiúsculas nem acentos.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Página do histórico"),
            @ApiResponse(responseCode = "400", description = "Busca com mais de " + ReportModuleFacade.MAX_SEARCH_LENGTH + " caracteres (code REPORT_SEARCH_TOO_LONG)")
    })
    public ResponseEntity<Page<ReportResponseDTO>> listReportsPaged(
            @ParameterObject @PageableDefault(size = 20, sort = { "createdAt", "id" }, direction = Sort.Direction.DESC) Pageable pageable,
            @Parameter(description = "Texto da busca (opcional, até " + ReportModuleFacade.MAX_SEARCH_LENGTH + " caracteres)") @RequestParam(required = false) String q,
            @AuthenticationPrincipal Jwt jwt) {
        // O dono entra na consulta (generated_by), não numa conferência depois de carregar; q só acrescenta condição.
        return ResponseEntity.ok(reportFacade.listOwned(jwt.getSubject(), q, pageable).map(ReportResponseDTO::from));
    }

    @GetMapping("/{id}/pdf")
    @Operation(summary = "Download de um relatório do histórico", description = "Devolve o PDF armazenado. Relatório de outro usuário não é encontrado.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "PDF retornado"),
            @ApiResponse(responseCode = "404", description = "Relatório não encontrado para este usuário"),
            @ApiResponse(responseCode = "409", description = "Ainda em geração (code REPORT_NOT_READY) ou falhou (code REPORT_FAILED)")
    })
    public ResponseEntity<InputStreamResource> downloadReport(
            @Parameter(description = "ID do relatório") @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {

        return reportFacade.openPdf(id, jwt.getSubject())
                .map(file -> ResponseEntity.ok()
                        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + file.fileName())
                        .contentType(MediaType.APPLICATION_PDF)
                        .body(new InputStreamResource(file.content())))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
