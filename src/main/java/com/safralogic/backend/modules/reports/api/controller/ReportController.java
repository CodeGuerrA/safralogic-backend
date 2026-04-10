package com.safralogic.backend.modules.reports.api.controller;

import java.io.IOException;

import jakarta.validation.Valid;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import com.safralogic.backend.modules.ai.application.worker.reports.ReportWorker;
import com.safralogic.backend.modules.reports.api.dto.AiReportResponseDTO;
import com.safralogic.backend.modules.reports.api.dto.ReportRequestDTO;
import com.safralogic.backend.modules.reports.application.service.GerarPdf;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class ReportController {

    private final GerarPdf gerarPdf;
    private final ReportWorker reportWorker;

    @GetMapping("/test-pdf")
    public ResponseEntity<byte[]> testPdf() throws IOException {
        byte[] pdfContent = gerarPdf.gerarPdfExemplo();

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=relatorio_teste.pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfContent);
    }

    @PostMapping("/generate")
    public ResponseEntity<byte[]> generateReport(
            @Valid @RequestBody ReportRequestDTO request,
            @AuthenticationPrincipal Jwt jwt) throws IOException {
        String userId = jwt.getSubject();

        // 🤖 Sintetiza o relatório com a IA
        AiReportResponseDTO aiData = reportWorker.generateSynthesizedReport(request, userId);

        // 📄 Gera o PDF com os dados da IA
        byte[] pdfContent = gerarPdf.gerarPdfRelatorioAi(request, aiData, userId);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=relatorio_safra.pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfContent);
    }
}
