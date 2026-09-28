package com.safralogic.backend.modules.soilanalysis.infrastructure.extraction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.content.Media;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.util.MimeType;

import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedSoilReport;

/**
 * O advisor da biblioteca (StructuredOutputValidationAdvisor, 1.1.3) foi
 * descartado por evidência: o schema que ele gera trata campo anulável como
 * obrigatório e não-nulo, e ele valida o texto cru, sem tirar o bloco ```json.
 * Um laudo correto com Na ou SMP nulos custava 3 chamadas com o PDF inteiro.
 * Estes testes guardam os dois casos, além do retry de verdade.
 */
class SoilReportOutputValidationAdvisorTest {

    /** Laudo válido e típico: vários campos legitimamente nulos. */
    static final String VALID = """
            {"labName":"Lab X","reportDate":"2026-08-01","protocol":"P-1","layers":[
             {"sampleLabel":null,"depthFromCm":0,"depthToCm":20,
              "calcium":{"value":2.5,"unit":"CMOLC_DM3"},"magnesium":{"value":1.2,"unit":"CMOLC_DM3"},
              "potassium":{"value":117,"unit":"MG_DM3"},"sodium":null,
              "aluminum":{"value":0.4,"unit":"CMOLC_DM3"},"potentialAcidity":{"value":6.0,"unit":"CMOLC_DM3"},
              "clay":{"value":350,"unit":"G_KG"},"phWater":5.4,"smpIndex":null,"organicMatter":null,
              "phosphorus":null,"declaredSumOfBases":null,"declaredTotalCec":null,
              "declaredBaseSaturation":null,"declaredAluminumSaturation":null}]}
            """;

    private static ExtractedSoilReport read(ScriptedChatModel model) {
        return ChatClient.create(model).prompt()
                .advisors(new SoilReportOutputValidationAdvisor(2))
                .user(u -> u.text("Extract every sampling depth.")
                        .media(new Media(MimeType.valueOf("application/pdf"),
                                new ByteArrayResource(new byte[] { 1, 2, 3 }))))
                .call()
                .entity(ExtractedSoilReport.class);
    }

    private static UserMessage lastUserMessage(ScriptedChatModel model, int call) {
        return model.prompts().get(call).getUserMessage();
    }

    @Test
    void validReportWithNulls_umaChamadaSo() {
        ScriptedChatModel model = new ScriptedChatModel(VALID);

        ExtractedSoilReport report = read(model);

        assertThat(model.prompts()).hasSize(1);
        assertThat(report.layers()).hasSize(1);
        assertThat(report.layers().get(0).sodium()).isNull();
    }

    @Test
    void validReportInsideJsonCodeBlock_umaChamadaSo() {
        ScriptedChatModel model = new ScriptedChatModel("```json\n" + VALID + "\n```");

        assertThat(read(model).layers()).hasSize(1);
        assertThat(model.prompts()).hasSize(1);
    }

    @Test
    void malformedThenValid_retentaComOErroEMantemOPdf() {
        ScriptedChatModel model = new ScriptedChatModel("Aqui estão os dados: {\"labName\": ", VALID);

        ExtractedSoilReport report = read(model);

        assertThat(report.labName()).isEqualTo("Lab X");
        assertThat(model.prompts()).hasSize(2);
        UserMessage retry = lastUserMessage(model, 1);
        assertThat(retry.getText()).contains("Extract every sampling depth.");
        assertThat(retry.getText()).contains("could not be read");
        // Sem o laudo anexado, a segunda tentativa não teria o que ler.
        assertThat(retry.getMedia()).hasSize(1);
        // A correção não vaza para a primeira chamada nem se acumula.
        assertThat(lastUserMessage(model, 0).getText()).doesNotContain("could not be read");
    }

    /* Unidade fora do contrato (enum ReportedUnit): o Jackson recusa, e o modelo recebe o motivo. */
    @Test
    void unitOutsideContractThenValid_retenta() {
        ScriptedChatModel model = new ScriptedChatModel(VALID.replace("\"MG_DM3\"", "\"PPM\""), VALID);

        assertThat(read(model).layers().get(0).potassium().value()).isEqualByComparingTo("117");
        assertThat(model.prompts()).hasSize(2);
        assertThat(lastUserMessage(model, 1).getText()).contains("PPM");
    }

    /* JSON válido sem as camadas: o serviço quebraria adiante; aqui vira retentativa. */
    @Test
    void reportWithoutLayersThenValid_retenta() {
        ScriptedChatModel model = new ScriptedChatModel("{\"labName\":\"Lab X\"}", VALID);

        assertThat(read(model).layers()).hasSize(1);
        assertThat(model.prompts()).hasSize(2);
        assertThat(lastUserMessage(model, 1).getText()).contains("layers");
    }

    /* Limite: 1 chamada + 2 retentativas. Esgotou, a falha segue para quem chamou. */
    @Test
    void alwaysInvalid_paraNaTerceiraChamadaEPropagaAFalha() {
        ScriptedChatModel model = new ScriptedChatModel("não é JSON");

        assertThatThrownBy(() -> read(model)).isInstanceOf(RuntimeException.class);
        assertThat(model.prompts()).hasSize(3);
    }
}
