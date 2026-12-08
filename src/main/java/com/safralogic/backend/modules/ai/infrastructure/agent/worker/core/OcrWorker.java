package com.safralogic.backend.modules.ai.infrastructure.agent.worker.core;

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
import com.safralogic.backend.modules.ai.application.port.AttachmentReader;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ModelText;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.SoilAnalysisResultFormatter;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilReportRedaction;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Slf4j
@Component
public class OcrWorker implements AttachmentReader {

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
      "image/jpeg", "image/png", "image/webp", "image/gif", "application/pdf");

  private static final String PDF = "application/pdf";

  private final ChatClient ocrAgent;
  private final SoilAnalysisResultFormatter resultFormatter;
  private final SoilReportRedaction soilReportRedaction;

  public OcrWorker(@Qualifier("ocrAgent") ChatClient ocrAgent, SoilAnalysisResultFormatter resultFormatter,
      SoilReportRedaction soilReportRedaction) {
    this.ocrAgent = ocrAgent;
    this.resultFormatter = resultFormatter;
    this.soilReportRedaction = soilReportRedaction;
  }

  /** Texto do laudo já seguro para o chat; {@link #extractTextStream} fica para quem precisa do texto cru. */
  @Override
  public Flux<String> read(String fileBase64, String mimeType) {
    return ModelText.safe(extractTextStream(fileBase64, mimeType));
  }

  /** Anexo solto, sem talhão: a redação do PDF procura só os padrões (CPF, CNPJ, e-mail e telefone). */
  public Flux<String> extractTextStream(String fileBase64, String mimeType) {
    return extractTextStream(fileBase64, mimeType, null, null);
  }

  /**
   * @param fieldId talhão do laudo guardado, para a redação cobrir também o nome do produtor e da fazenda; nulo no
   *                anexo solto
   * @param userId  usuário do token, que lê esses nomes pelas fachadas com a posse conferida
   */
  public Flux<String> extractTextStream(String fileBase64, String mimeType, Long fieldId, String userId) {
    if (fileBase64 == null || fileBase64.isEmpty()) {
      return Flux.error(new AiIntegrationException("Arquivo obrigatório para extração OCR"));
    }

    if (mimeType == null || !ALLOWED_MIME_TYPES.contains(mimeType)) {
      return Flux.error(new AiIntegrationException(
          "Formato não suportado: " + mimeType + ". Formatos aceitos: " + ALLOWED_MIME_TYPES));
    }

    byte[] fileBytes;
    try {
      fileBytes = Base64.getDecoder().decode(fileBase64);
    } catch (IllegalArgumentException e) {
      return Flux.error(new AiIntegrationException("Base64 inválido: o arquivo enviado está corrompido ou incompleto.", e));
    }

    // LGPD: o PDF sai sem os dados pessoais, pela mesma redação da leitura de laudos. Imagem não tem camada de texto
    // para achar o dado e vai como chegou (limite conhecido). Falha na redação para aqui: o modelo não é chamado.
    if (PDF.equals(mimeType)) {
      try {
        fileBytes = soilReportRedaction.redactForModel(fileBytes, fieldId, userId);
      } catch (RuntimeException e) {
        log.warn("Laudo não enviado ao modelo: a proteção dos dados pessoais falhou ({})", e.getClass().getSimpleName());
        return Flux.error(new AiIntegrationException(
            "Não foi possível proteger os dados pessoais do documento; ele não foi enviado.", e));
      }
    }

    return extractRaw(fileBytes, mimeType)
        .filter(raw -> !raw.isBlank())
        .switchIfEmpty(Mono.error(new AiIntegrationException("Nenhum dado extraído do documento")))
        .flatMapMany(resultFormatter::normalizeStream);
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
        // O usuário recebe a frase fixa; a falha de verdade (cota, 5xx, tempo esgotado) fica aqui, no log.
        // Toda falha deste trecho é do modelo: o ocrAgent não tem advisor do projeto (AiConfig).
        .doOnError(e -> log.error("Falha do modelo na extração do documento", e))
        .onErrorMap(e -> new AiIntegrationException("Falha na extração dos dados do documento. Tente novamente em instantes.", e));
  }
}
