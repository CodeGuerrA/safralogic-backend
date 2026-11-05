package com.safralogic.backend.modules.reports.api.controller;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;

import jakarta.validation.Valid;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import com.safralogic.backend.modules.ai.application.worker.reports.ReportWorker;
import com.safralogic.backend.modules.reports.api.dto.AiReportResponseDTO;
import com.safralogic.backend.modules.reports.api.dto.ReportRequestDTO;
import com.safralogic.backend.modules.reports.api.dto.ReportResponseDTO;
import com.safralogic.backend.modules.reports.application.service.GerarPdf;
import com.safralogic.backend.modules.reports.application.service.StoreGeneratedReportService;
import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.port.ReportFindPort;
import com.safralogic.backend.modules.reports.domain.port.ReportListPort;
import com.safralogic.backend.modules.storage.domain.port.StorageReadPort;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class ReportController {

    private final GerarPdf gerarPdf;
    private final ReportWorker reportWorker;
    private final StoreGeneratedReportService storeGeneratedReportService;
    private final ReportListPort reportListPort;
    private final ReportFindPort reportFindPort;
    private final StorageReadPort storageReadPort;

    @GetMapping("/test-pdf")
    public ResponseEntity<byte[]> testPdf() throws IOException {
        byte[] pdfContent = gerarPdf.gerarPdfExemplo();

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=relatorio_teste.pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfContent);
    }

    @PostMapping("/generate")
    @Operation(summary = "Gerar relatório", description = "Monta o PDF, arquiva no storage e devolve o metadado. O arquivo é obtido depois por /reports/{id}/pdf.")
    public ResponseEntity<ReportResponseDTO> generateReport(
            @Valid @RequestBody ReportRequestDTO request,
            @AuthenticationPrincipal Jwt jwt) throws IOException {
        String userId = jwt.getSubject();

        // Reenvio do app (clientRequestId): devolve o já arquivado, sem montar o PDF nem chamar a IA.
        Optional<Report> replay = storeGeneratedReportService.findReplay(request, userId);
        if (replay.isPresent()) {
            return ResponseEntity.status(HttpStatus.CREATED).body(ReportResponseDTO.from(replay.get()));
        }

        byte[] pdfContent = request.isUseAi()
                ? generateWithAi(request, userId)
                : gerarPdf.gerarPdfRelatorio(request, userId);

        // Devolve o metadado, não os bytes: o PDF já está arquivado e a tela o
        // busca sob demanda no preview ou no download. Trafegar o arquivo aqui
        // seria mandá-lo duas vezes para quem só quer ver a linha na lista.
        Report report = storeGeneratedReportService.archive(request, pdfContent, buildFileName(request), userId,
                JwtDisplayName.of(jwt));

        return ResponseEntity.status(HttpStatus.CREATED).body(ReportResponseDTO.from(report));
    }

    @GetMapping
    @Operation(summary = "Histórico de relatórios", description = "Lista os relatórios gerados pelo usuário autenticado, do mais recente para o mais antigo.")
    public ResponseEntity<List<ReportResponseDTO>> listReports(@AuthenticationPrincipal Jwt jwt) {
        List<ReportResponseDTO> reports = reportListPort.listByOwner(jwt.getSubject()).stream()
                .map(ReportResponseDTO::from)
                .toList();

        return ResponseEntity.ok(reports);
    }

    @GetMapping("/paged")
    @Operation(summary = "Histórico de relatórios paginado", description = "Página do histórico do usuário autenticado, 20 por página, do mais recente para o mais antigo. Rota nova, feita para o app: GET /reports segue devolvendo a lista inteira para o web.")
    public ResponseEntity<Page<ReportResponseDTO>> listReportsPaged(
            @ParameterObject @PageableDefault(size = 20, sort = { "createdAt", "id" }, direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal Jwt jwt) {
        // O dono entra na consulta (generated_by), não numa conferência depois de carregar.
        return ResponseEntity.ok(reportListPort.listByOwner(jwt.getSubject(), pageable).map(ReportResponseDTO::from));
    }

    @GetMapping("/{id}/pdf")
    @Operation(summary = "Download de um relatório do histórico", description = "Devolve o PDF armazenado. Relatório de outro usuário não é encontrado.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "PDF retornado"),
            @ApiResponse(responseCode = "404", description = "Relatório não encontrado para este usuário")
    })
    public ResponseEntity<InputStreamResource> downloadReport(
            @Parameter(description = "ID do relatório") @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {

        // A autorização está na consulta: id de outro dono simplesmente não é
        // encontrado, então não há comparação para alguém esquecer de escrever.
        return reportFindPort.findByIdAndOwner(id, jwt.getSubject())
                .map(report -> ResponseEntity.ok()
                        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + report.getFileName())
                        .contentType(MediaType.APPLICATION_PDF)
                        .body(new InputStreamResource(storageReadPort.getObject(report.getObjectKey()))))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * Falha da IA degrada para o relatório sem síntese, em vez de derrubar a
     * geração inteira ou imprimir a exceção dentro do documento. Relatório sem
     * síntese é útil; relatório com mensagem de erro no corpo, não.
     */
    private byte[] generateWithAi(ReportRequestDTO request, String userId) throws IOException {
        Optional<AiReportResponseDTO> aiData = reportWorker.generateSynthesizedReport(request, userId);

        if (aiData.isEmpty()) {
            log.warn("Síntese da IA indisponível; gerando relatório sem ela. farmId={}, cycleId={}",
                    request.getFarmId(), request.getCycleId());
            return gerarPdf.gerarPdfRelatorio(request, userId);
        }
        return gerarPdf.gerarPdfRelatorioAi(request, aiData.get(), userId);
    }

    private String buildFileName(ReportRequestDTO request) {
        String stamp = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        return "relatorio-" + request.getType().getWireValue() + "-" + stamp + ".pdf";
    }

}
