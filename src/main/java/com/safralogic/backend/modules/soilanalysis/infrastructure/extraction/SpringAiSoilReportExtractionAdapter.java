package com.safralogic.backend.modules.soilanalysis.infrastructure.extraction;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ResponseEntity;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.content.Media;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Component;
import org.springframework.util.MimeType;

import java.util.List;

import com.anthropic.errors.BadRequestException;

import tools.jackson.core.JacksonException;

import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedSoilReport;
import com.safralogic.backend.modules.soilanalysis.domain.model.PersonalDataTerms;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilReportExtractionPort;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilReportRedactionPort;
import com.safralogic.backend.modules.soilanalysis.infrastructure.pdf.PdfPageRenderer;

import lombok.extern.slf4j.Slf4j;

/**
 * Lê o laudo em PDF pelo modelo multimodal e devolve os valores tipados.
 *
 * O módulo Anthropic do Spring AI aceita PDF como entrada multimodal, então o
 * arquivo vai inteiro, sem OCR intermediário — mas só depois da redação dos dados
 * pessoais ({@link SoilReportRedactionPort}).
 */
@Slf4j
@Component
public class SpringAiSoilReportExtractionAdapter implements SoilReportExtractionPort {

    private static final MimeType PDF = MimeType.valueOf("application/pdf");
    private static final MimeType PNG = MimeType.valueOf("image/png");

    /**
     * Retentativas quando a resposta não vira um laudo legível (EXT-03). Cada uma
     * reenvia o laudo inteiro; 2 corrige o deslize ocasional sem multiplicar o
     * custo de um laudo que o modelo não consegue ler.
     */
    private static final int MAX_SCHEMA_RETRIES = 2;

    /** O prompt versionado em src/main/resources/prompts (EXT-06); o texto antigo está no changelog. */
    private static final SoilReportExtractionPrompt PROMPT = SoilReportExtractionPrompt.load();

    private final ChatClient ocrAgent;
    private final SoilReportRedactionPort redaction;
    private final PdfPageRenderer pageRenderer;
    // Só nesta chamada: o bean ocrAgent é compartilhado com o OcrWorker.
    private final SoilReportOutputValidationAdvisor outputValidation =
            new SoilReportOutputValidationAdvisor(MAX_SCHEMA_RETRIES);

    public SpringAiSoilReportExtractionAdapter(@Qualifier("ocrAgent") ChatClient ocrAgent,
            SoilReportRedactionPort redaction, PdfPageRenderer pageRenderer) {
        this.ocrAgent = ocrAgent;
        this.redaction = redaction;
        this.pageRenderer = pageRenderer;
    }

    @Override
    public ExtractedSoilReport extract(byte[] pdfBytes, PersonalDataTerms knownTerms) {
        if (pdfBytes == null || pdfBytes.length == 0) {
            throw new IllegalArgumentException("PDF vazio: nada a extrair");
        }

        log.info("Extraindo laudo de solo: {} bytes", pdfBytes.length);

        // LGPD: antes de qualquer envio, nos dois caminhos (PDF e imagens). A redação já devolve o PDF
        // normalizado; se a conferência achar dado pessoal sobrando, ela lança e nada sai daqui.
        byte[] redacted = redaction.redact(pdfBytes, knownTerms).pdf();

        try {
            return readAsPdf(redacted).withPromptVersion(SoilReportExtractionPrompt.VERSION);
        } catch (RuntimeException pdfFailure) {
            // Se a API recusou o arquivo, retentar a MESMA chamada não adianta: a
            // segunda tentativa vai por outro caminho — cada página como imagem, que
            // é o que funciona quando a estrutura do PDF não é aceita nem depois de
            // normalizada. Resposta fora do contrato já foi retentada no próprio PDF
            // pelo SoilReportOutputValidationAdvisor; chega aqui só se não corrigiu.
            // Só esses dois motivos trocam de caminho: limite de taxa, chave inválida,
            // timeout ou API fora do ar não melhoram por imagem e custariam uma segunda
            // leitura paga à toa.
            if (!fileRejectedOrUnreadable(pdfFailure)) {
                throw pdfFailure;
            }
            log.warn("Leitura como PDF falhou ({}); caindo para imagem por página",
                    pdfFailure.getMessage());
            return readAsImages(redacted).withPromptVersion(SoilReportExtractionPrompt.VERSION);
        }
    }

    /**
     * A leitura em PDF falhou por causa do arquivo: a API devolveu 400 (requisição inválida, é como ela
     * recusa um PDF) ou a resposta seguiu fora do contrato depois das retentativas (falha de parse).
     * Desde o Spring AI 2.0 a chamada passa pelo SDK oficial da Anthropic, que devolve o 400 como
     * {@link BadRequestException}; o conversor de saída usa Jackson 3 e a {@link JacksonException} chega direta ou embrulhada.
     */
    private static boolean fileRejectedOrUnreadable(RuntimeException failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause() == cause ? null : cause.getCause()) {
            if (cause instanceof JacksonException) {
                return true;
            }
            if (cause instanceof BadRequestException) {
                return true;
            }
        }
        return false;
    }

    private ExtractedSoilReport readAsPdf(byte[] pdfBytes) {
        return withUsageLogged(ocrAgent.prompt()
                .system(PROMPT.text())
                .advisors(outputValidation)
                .user(u -> u
                        .text("Extract every sampling depth from this soil analysis report.")
                        .media(new Media(PDF, new ByteArrayResource(pdfBytes))))
                .call()
                .responseEntity(ExtractedSoilReport.class));
    }

    private ExtractedSoilReport readAsImages(byte[] pdfBytes) {
        List<byte[]> pages = pageRenderer.renderPages(pdfBytes);
        log.info("Lendo o laudo como {} imagem(ns)", pages.size());

        return withUsageLogged(ocrAgent.prompt()
                .system(PROMPT.text())
                .advisors(outputValidation)
                .user(u -> {
                    u.text("Extract every sampling depth from this soil analysis report. "
                            + "Each image is one page of the same report.");
                    pages.forEach(page -> u.media(new Media(PNG, new ByteArrayResource(page))));
                })
                .call()
                .responseEntity(ExtractedSoilReport.class));
    }

    /**
     * Tokens da chamada que produziu o laudo, no log (EXT-10: custo por extração). As
     * retentativas do advisor e a queda para imagens também gastam; o total de cada
     * chamada fica na métrica gen_ai.client.token.usage do Spring AI.
     */
    private static ExtractedSoilReport withUsageLogged(ResponseEntity<ChatResponse, ExtractedSoilReport> response) {
        ChatResponse chatResponse = response.response();
        Usage usage = chatResponse == null || chatResponse.getMetadata() == null
                ? null
                : chatResponse.getMetadata().getUsage();
        if (usage != null) {
            log.info("Laudo lido pelo modelo: tokens entrada={}, saída={}, total={}",
                    usage.getPromptTokens(), usage.getCompletionTokens(), usage.getTotalTokens());
        }
        return response.entity();
    }
}
