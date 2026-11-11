package com.safralogic.backend.modules.soilanalysis.infrastructure.extraction;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ResponseEntity;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.content.Media;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Component;
import org.springframework.util.MimeType;

import java.util.List;

import com.fasterxml.jackson.core.JsonProcessingException;

import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedSoilReport;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilReportExtractionPort;
import com.safralogic.backend.modules.soilanalysis.infrastructure.pdf.PdfNormalizer;
import com.safralogic.backend.modules.soilanalysis.infrastructure.pdf.PdfPageRenderer;

import lombok.extern.slf4j.Slf4j;

/**
 * Lê o laudo em PDF pelo modelo multimodal e devolve os valores tipados.
 *
 * O módulo Anthropic do Spring AI aceita PDF como entrada multimodal, então o
 * arquivo vai inteiro, sem OCR intermediário.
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
    private final PdfNormalizer normalizer;
    private final PdfPageRenderer pageRenderer;
    // Só nesta chamada: o bean ocrAgent é compartilhado com o OcrWorker.
    private final SoilReportOutputValidationAdvisor outputValidation =
            new SoilReportOutputValidationAdvisor(MAX_SCHEMA_RETRIES);

    public SpringAiSoilReportExtractionAdapter(@Qualifier("ocrAgent") ChatClient ocrAgent,
            PdfNormalizer normalizer, PdfPageRenderer pageRenderer) {
        this.ocrAgent = ocrAgent;
        this.normalizer = normalizer;
        this.pageRenderer = pageRenderer;
    }

    @Override
    public ExtractedSoilReport extract(byte[] pdfBytes) {
        if (pdfBytes == null || pdfBytes.length == 0) {
            throw new IllegalArgumentException("PDF vazio: nada a extrair");
        }

        log.info("Extraindo laudo de solo: {} bytes", pdfBytes.length);

        byte[] normalizado = normalizer.normalize(pdfBytes);

        try {
            return lerComoPdf(normalizado).withPromptVersion(SoilReportExtractionPrompt.VERSION);
        } catch (RuntimeException falhaNoPdf) {
            // Se a API recusou o arquivo, retentar a MESMA chamada não adianta: a
            // segunda tentativa vai por outro caminho — cada página como imagem, que
            // é o que funciona quando a estrutura do PDF não é aceita nem depois de
            // normalizada. Resposta fora do contrato já foi retentada no próprio PDF
            // pelo SoilReportOutputValidationAdvisor; chega aqui só se não corrigiu.
            // Só esses dois motivos trocam de caminho: limite de taxa, chave inválida,
            // timeout ou API fora do ar não melhoram por imagem e custariam uma segunda
            // leitura paga à toa.
            if (!arquivoRecusadoOuIlegivel(falhaNoPdf)) {
                throw falhaNoPdf;
            }
            log.warn("Leitura como PDF falhou ({}); caindo para imagem por página",
                    falhaNoPdf.getMessage());
            return lerComoImagens(normalizado).withPromptVersion(SoilReportExtractionPrompt.VERSION);
        }
    }

    /**
     * A leitura em PDF falhou por causa do arquivo: a API devolveu 400 (requisição inválida, é como ela
     * recusa um PDF) ou a resposta seguiu fora do contrato depois das retentativas (falha de parse).
     * O Spring AI classifica todo 4xx como NonTransientAiException com a mensagem "<status> - <corpo>".
     */
    private static boolean arquivoRecusadoOuIlegivel(RuntimeException falha) {
        for (Throwable causa = falha; causa != null; causa = causa.getCause() == causa ? null : causa.getCause()) {
            if (causa instanceof JsonProcessingException) {
                return true;
            }
            if (causa instanceof NonTransientAiException && String.valueOf(causa.getMessage()).startsWith("400")) {
                return true;
            }
        }
        return false;
    }

    private ExtractedSoilReport lerComoPdf(byte[] pdfBytes) {
        return comUsoNoLog(ocrAgent.prompt()
                .system(PROMPT.text())
                .advisors(outputValidation)
                .user(u -> u
                        .text("Extract every sampling depth from this soil analysis report.")
                        .media(new Media(PDF, new ByteArrayResource(pdfBytes))))
                .call()
                .responseEntity(ExtractedSoilReport.class));
    }

    private ExtractedSoilReport lerComoImagens(byte[] pdfBytes) {
        List<byte[]> paginas = pageRenderer.renderPages(pdfBytes);
        log.info("Lendo o laudo como {} imagem(ns)", paginas.size());

        return comUsoNoLog(ocrAgent.prompt()
                .system(PROMPT.text())
                .advisors(outputValidation)
                .user(u -> {
                    u.text("Extract every sampling depth from this soil analysis report. "
                            + "Each image is one page of the same report.");
                    paginas.forEach(pagina -> u.media(new Media(PNG, new ByteArrayResource(pagina))));
                })
                .call()
                .responseEntity(ExtractedSoilReport.class));
    }

    /**
     * Tokens da chamada que produziu o laudo, no log (EXT-10: custo por extração). As
     * retentativas do advisor e a queda para imagens também gastam; o total de cada
     * chamada fica na métrica gen_ai.client.token.usage do Spring AI.
     */
    private static ExtractedSoilReport comUsoNoLog(ResponseEntity<ChatResponse, ExtractedSoilReport> resposta) {
        ChatResponse chatResponse = resposta.response();
        Usage uso = chatResponse == null || chatResponse.getMetadata() == null
                ? null
                : chatResponse.getMetadata().getUsage();
        if (uso != null) {
            log.info("Laudo lido pelo modelo: tokens entrada={}, saída={}, total={}",
                    uso.getPromptTokens(), uso.getCompletionTokens(), uso.getTotalTokens());
        }
        return resposta.entity();
    }
}
