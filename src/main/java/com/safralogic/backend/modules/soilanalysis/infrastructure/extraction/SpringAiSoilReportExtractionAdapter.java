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

    private static final String PROMPT = """
            You read Brazilian soil analysis lab reports and return their values.

            Rules:
            - Return ONE ENTRY PER RESULT ROW of the report, in the order they appear.
            - A row may be a sampling DEPTH (e.g. 0-20, 20-40 cm) or a numbered SAMPLE
              (e.g. 122913/19). When the row is a depth, fill depthFromCm and depthToCm.
              When the row is a sample, fill sampleLabel and leave both depths null.
              NEVER invent a depth that the report does not state.
            - For every cation concentration return the value EXACTLY as printed and the
              unit as printed: CMOLC_DM3, MMOLC_DM3 or MG_DM3. NEVER convert a value.
            - Clay is reported in PERCENT or G_KG; return the printed value and its unit.
            - If the report prints the computed indices (SB, CTC/T, V%, m%), return them in
              the declared* fields exactly as printed. If it does not print them, leave
              those fields null.
            - Southern Brazilian reports (RS/SC) print an "Índice SMP" column: return it in
              smpIndex. Reports from other regions do not have it; leave it null.
            - A field that does not appear in the report is null. Never invent a value,
              never estimate, never fill a gap with a typical value.
            - Phosphorus (P) and potassium (K) carry the extraction method the report
              states: RESIN, MEHLICH_1, MEHLICH_3 or BRAY_1 in phosphorusMethod and
              potassiumMethod. The method may be printed in the column header, in a
              footnote or in a methods table. If it states a method outside this list
              (e.g. NH4Cl), return OTHER. NEVER invent a method: if the report does not
              state it, return UNKNOWN.
            - Organic matter: return the value exactly as printed in organicMatter and its
              unit in organicMatterUnit: G_DM3, PERCENT, G_KG or DAG_KG. NEVER convert it.
            - pH in CaCl2 goes in phCacl2, separate from the pH in water (phWater).
            - Sulfur, boron, copper, iron, manganese and zinc only in mg/dm3 (ppm is the
              same number). If one is printed in another unit, or as "--", return null.
            - Sand and silt, like clay, with the printed value and unit (PERCENT or G_KG).
            """;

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
            return lerComoPdf(normalizado);
        } catch (RuntimeException falhaNoPdf) {
            // Se a API recusou o arquivo, retentar a MESMA chamada não adianta: a
            // segunda tentativa vai por outro caminho — cada página como imagem, que
            // é o que funciona quando a estrutura do PDF não é aceita nem depois de
            // normalizada. Resposta fora do contrato já foi retentada no próprio PDF
            // pelo SoilReportOutputValidationAdvisor; chega aqui só se não corrigiu.
            log.warn("Leitura como PDF falhou ({}); caindo para imagem por página",
                    falhaNoPdf.getMessage());
            return lerComoImagens(normalizado);
        }
    }

    private ExtractedSoilReport lerComoPdf(byte[] pdfBytes) {
        return comUsoNoLog(ocrAgent.prompt()
                .system(PROMPT)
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
                .system(PROMPT)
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
