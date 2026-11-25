package com.safralogic.backend.modules.soilanalysis.infrastructure.extraction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import com.anthropic.core.JsonValue;
import com.anthropic.core.http.Headers;
import com.anthropic.errors.BadRequestException;
import com.anthropic.errors.InternalServerException;
import com.anthropic.errors.RateLimitException;

import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedSoilReport;
import com.safralogic.backend.modules.soilanalysis.infrastructure.pdf.PdfNormalizer;
import com.safralogic.backend.modules.soilanalysis.infrastructure.pdf.PdfPageRenderer;

/**
 * Guardas de entrada e o caminho da leitura. A chamada ao modelo usa um
 * ChatClient de verdade sobre um modelo roteirizado (ScriptedChatModel): a API
 * fluente não é mockada, e o que se prova é o que o adapter manda e quantas vezes.
 * Quem prova a leitura de um laudo real continua sendo o E2E com PDF.
 */
class SpringAiSoilReportExtractionAdapterTest {

    private final SpringAiSoilReportExtractionAdapter adapter =
            new SpringAiSoilReportExtractionAdapter(
                    mock(ChatClient.class), new PdfNormalizer(), new PdfPageRenderer());

    private static byte[] onePagePdf() throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            doc.addPage(new PDPage());
            doc.save(out);
            return out.toByteArray();
        }
    }

    private static SpringAiSoilReportExtractionAdapter adapterOver(org.springframework.ai.chat.model.ChatModel model) {
        return new SpringAiSoilReportExtractionAdapter(
                ChatClient.create(model), new PdfNormalizer(), new PdfPageRenderer());
    }

    private static String mediaType(Prompt prompt) {
        return prompt.getUserMessage().getMedia().get(0).getMimeType().toString();
    }

    @Test
    void extract_emptyPdf_lancaIllegalArgument() {
        assertThatThrownBy(() -> adapter.extract(new byte[0]))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("vazio");
    }

    @Test
    void extract_nullPdf_lancaIllegalArgument() {
        assertThatThrownBy(() -> adapter.extract(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("vazio");
    }

    /*
     * Critério do EXT-03: resposta fora do contrato → segunda tentativa → sucesso.
     * Antes, o erro de parse caía no fallback de imagens (outra leitura inteira);
     * agora o PDF é reenviado com o motivo, e as imagens nem são geradas.
     */
    @Test
    void extract_respostaForaDoContrato_retentaNoPdfSemCairParaImagens() throws Exception {
        ScriptedChatModel model = new ScriptedChatModel("não é JSON",
                SoilReportOutputValidationAdvisorTest.VALID);

        ExtractedSoilReport report = adapterOver(model).extract(onePagePdf());

        assertThat(report.layers()).hasSize(1);
        // EXT-06: a leitura sai carimbada com a versão do prompt em uso (v3 desde a EXT-05).
        assertThat(report.promptVersion()).isEqualTo(SoilReportExtractionPrompt.VERSION);
        assertThat(model.prompts().get(0).getSystemMessage().getText()).contains("columnHeaders");
        assertThat(model.prompts()).hasSize(2);
        assertThat(model.prompts()).extracting(SpringAiSoilReportExtractionAdapterTest::mediaType)
                .containsOnly("application/pdf");
    }

    /* Esgotadas as retentativas no PDF, vale o fallback que já existia: página como imagem. */
    @Test
    void extract_pdfSempreForaDoContrato_caiParaImagensComAsMesmasRetentativas() throws Exception {
        ScriptedChatModel model = new ScriptedChatModel("não é JSON", "não é JSON", "não é JSON",
                SoilReportOutputValidationAdvisorTest.VALID);

        ExtractedSoilReport report = adapterOver(model).extract(onePagePdf());

        assertThat(report.layers()).hasSize(1);
        assertThat(model.prompts()).hasSize(4);
        assertThat(mediaType(model.prompts().get(2))).isEqualTo("application/pdf");
        assertThat(mediaType(model.prompts().get(3))).isEqualTo("image/png");
    }

    /** Modelo que falha na primeira chamada com o erro dado e responde um laudo válido nas seguintes. */
    private static final class FailingOnceChatModel implements ChatModel {
        private final RuntimeException failure;
        private final List<Prompt> prompts = new ArrayList<>();

        FailingOnceChatModel(RuntimeException failure) {
            this.failure = failure;
        }

        @Override
        public ChatResponse call(Prompt prompt) {
            prompts.add(prompt);
            if (prompts.size() == 1) {
                throw failure;
            }
            return new ChatResponse(List.of(new Generation(
                    new AssistantMessage(SoilReportOutputValidationAdvisorTest.VALID))));
        }

        int callCount() {
            return prompts.size();
        }

        Prompt lastPrompt() {
            return prompts.get(prompts.size() - 1);
        }
    }

    /*
     * Limite de taxa (429), chave inválida (401), timeout: ler o laudo de novo como imagem não ajuda e
     * custaria uma segunda chamada paga. O erro sobe na primeira chamada.
     */
    @Test
    void extract_limiteDeTaxa_naoCaiParaImagens() throws Exception {
        // Desde o Spring AI 2.0 o erro da API chega como a exceção do SDK oficial da Anthropic.
        FailingOnceChatModel model = new FailingOnceChatModel(RateLimitException.builder()
                .headers(Headers.builder().build())
                .body(JsonValue.from(Map.of("error", "rate_limit_error")))
                .build());

        assertThatThrownBy(() -> adapterOver(model).extract(onePagePdf()))
                .isInstanceOf(RateLimitException.class);

        assertThat(model.callCount()).isEqualTo(1);
    }

    @Test
    void extract_apiForaDoAr_naoCaiParaImagens() throws Exception {
        FailingOnceChatModel model = new FailingOnceChatModel(InternalServerException.builder()
                .statusCode(503)
                .headers(Headers.builder().build())
                .body(JsonValue.from(Map.of("error", "overloaded")))
                .build());

        assertThatThrownBy(() -> adapterOver(model).extract(onePagePdf())).isInstanceOf(InternalServerException.class);

        assertThat(model.callCount()).isEqualTo(1);
    }

    /* A API recusou o PDF (400): aí sim vale a leitura por imagem. */
    @Test
    void extract_pdfRecusadoPelaApi_caiParaImagens() throws Exception {
        FailingOnceChatModel model = new FailingOnceChatModel(BadRequestException.builder()
                .headers(Headers.builder().build())
                .body(JsonValue.from(Map.of("message", "The PDF specified was not valid")))
                .build());

        ExtractedSoilReport report = adapterOver(model).extract(onePagePdf());

        assertThat(report.layers()).hasSize(1);
        assertThat(model.callCount()).isEqualTo(2);
        assertThat(mediaType(model.lastPrompt())).isEqualTo("image/png");
    }
}
