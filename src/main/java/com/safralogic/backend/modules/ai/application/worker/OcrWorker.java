package com.safralogic.backend.modules.ai.application.worker;

import java.util.Base64;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.content.Media;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Component;
import org.springframework.util.MimeType;

import com.safralogic.backend.modules.ai.application.exception.AiIntegrationException;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
public class OcrWorker {

    private static final String EXTRACTION_PROMPT = """
            You are a precision document extraction system.
            Your ONLY task is to extract all data from this soil analysis lab report and return it as JSON.

            RULES:
            1. Preserve ALL column names EXACTLY as they appear in the document.
               Do NOT translate, rename, or normalize column names.
            2. Extract ALL samples and rows found in the document.
            3. Extract lab metadata: lab name, report date, total number of samples.
            4. If a value is missing, illegible, or not present, use null.
            5. Output ONLY valid JSON — no explanation, no markdown, no preamble, no code block.

            REQUIRED OUTPUT FORMAT:
            {
              "lab": "exact lab name from document or null",
              "data_laudo": "YYYY-MM-DD or null",
              "num_amostras": <integer>,
              "amostras": [
                {
                  "id": "sample identifier as shown in document",
                  "campos": {
                    "EXACT_COLUMN_NAME_FROM_LAB": "value as shown"
                  }
                }
              ]
            }
            """;

    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp", "image/gif", "application/pdf"
    );

    private final ChatClient ocrAgent;
    private final SoilAnalysisResultFormatter soilAnalysisWorker;

    public OcrWorker(@Qualifier("ocrAgent") ChatClient ocrAgent, SoilAnalysisResultFormatter soilAnalysisWorker) {
        this.ocrAgent = ocrAgent;
        this.soilAnalysisWorker = soilAnalysisWorker;
    }

    public Flux<String> extractTextStream(String fileBase64, String mimeType, String userMessage) {
        if (fileBase64 == null || fileBase64.isEmpty()) {
            return Flux.error(new AiIntegrationException("Arquivo obrigatório para extração OCR"));
        }

        if (!ALLOWED_MIME_TYPES.contains(mimeType)) {
            return Flux.error(new AiIntegrationException(
                    "Formato não suportado: " + mimeType + ". Formatos aceitos: " + ALLOWED_MIME_TYPES));
        }

        byte[] fileBytes;
        try {
            fileBytes = Base64.getDecoder().decode(fileBase64);
        } catch (IllegalArgumentException e) {
            return Flux.error(new AiIntegrationException("Base64 inválido: " + e.getMessage(), e));
        }

        return extractRaw(fileBytes, mimeType)
                .filter(raw -> !raw.isBlank())
                .switchIfEmpty(Mono.error(new AiIntegrationException("Nenhum dado extraído do documento")))
                .flatMapMany(soilAnalysisWorker::normalizeStream);
    }

    private Mono<String> extractRaw(byte[] fileBytes, String mimeType) {
        return ocrAgent.prompt()
                .system(EXTRACTION_PROMPT)
                .user(u -> u
                        .text("Extract all data from this lab report.")
                        .media(new Media(MimeType.valueOf(mimeType), new ByteArrayResource(fileBytes))))
                .stream()
                .content()
                .collect(Collectors.joining())
                .onErrorMap(
                        e -> !(e instanceof AiIntegrationException),
                        e -> new AiIntegrationException("Falha na extração Vision: " + e.getMessage(), e));
    }
}
