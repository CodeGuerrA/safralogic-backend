package com.safralogic.backend.modules.soilanalysis.infrastructure.extraction.accuracy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.anthropic.api.AnthropicApi;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.retry.support.RetryTemplate;
import org.springframework.web.client.RestClient;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedSoilReport;
import com.safralogic.backend.modules.soilanalysis.infrastructure.extraction.SpringAiSoilReportExtractionAdapter;
import com.safralogic.backend.modules.soilanalysis.infrastructure.extraction.accuracy.ExtractionAccuracy.FieldCheck;
import com.safralogic.backend.modules.soilanalysis.infrastructure.pdf.PdfNormalizer;
import com.safralogic.backend.modules.soilanalysis.infrastructure.pdf.PdfPageRenderer;

/**
 * Dataset-ouro (EXT-04): lê cada laudo de src/test/resources/soil-reports pelo adaptador de
 * produção, compara com o gabarito conferido por pessoa e grava o relatório em
 * target/soil-report-accuracy. Chama a API da Anthropic e custa dinheiro, por isso fica fora
 * do build padrão:
 *
 * <pre>ANTHROPIC_API_KEY=... ./mvnw test -Dgroups=llm -Dsurefire.excludedGroups= -Dtest=SoilReportExtractionAccuracyTest</pre>
 *
 * Regra: nenhuma mudança de prompt ou de modelo da leitura entra sem rodar este teste.
 */
@Tag("llm")
class SoilReportExtractionAccuracyTest {

    private static final Logger log = LoggerFactory.getLogger(SoilReportExtractionAccuracyTest.class);
    private static final String DATASET = "/soil-reports/";
    private static final Path REPORT_DIR = Path.of("target", "soil-report-accuracy");
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Path MAIN_PROPERTIES = Path.of("src", "main", "resources", "application.properties");

    private record Case(String id, String pdf, String expected, List<String> covers) {
    }

    private record Manifest(List<Case> cases) {
    }

    @Test
    void leituraDoDatasetOuro_atingeAsMetas() throws IOException {
        String apiKey = System.getenv("ANTHROPIC_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            fail("Defina ANTHROPIC_API_KEY para rodar o teste de acurácia da leitura de laudos.");
        }
        Properties config = applicationProperties();
        String model = config.getProperty("safralogic.ai.ocr-model");
        SpringAiSoilReportExtractionAdapter adapter = new SpringAiSoilReportExtractionAdapter(
                ocrAgent(apiKey, model, config), new PdfNormalizer(), new PdfPageRenderer());

        List<FieldCheck> checks = new ArrayList<>();
        for (Case report : JSON.readValue(resource("manifest.json"), Manifest.class).cases()) {
            ExtractedSoilReport expected = JSON.readValue(resource(report.expected()), ExtractedSoilReport.class);
            ExtractedSoilReport actual = adapter.extract(resource(report.pdf()).readAllBytes());
            Files.createDirectories(REPORT_DIR);
            JSON.writerWithDefaultPrettyPrinter().writeValue(REPORT_DIR.resolve(report.id() + ".lido.json").toFile(),
                    actual);
            checks.addAll(ExtractionAccuracy.compare(report.id(), expected, actual));
        }

        AccuracyReport result = AccuracyReport.of(checks);
        Path markdown = REPORT_DIR.resolve("relatorio.md");
        Files.writeString(markdown, result.toMarkdown(model), StandardCharsets.UTF_8);
        log.info("Acurácia da leitura por grupo: {}; por laudo: {}; erros: {}; relatório: {}", result.byGroup(),
                result.byCase(), result.errors().size(), markdown.toAbsolutePath());

        assertThat(result.meetsTargets())
                .as("metas: cátions ≥ 95 %% e unidades 100 %% (veja %s)", markdown)
                .isTrue();
    }

    /**
     * O mesmo cliente do bean ocrAgent (AiConfig): o modelo de safralogic.ai.ocr-model com as
     * opções globais do chat e o timeout de leitura de spring.http.client.read-timeout — sem
     * ele, o cliente montado à mão cai em ~10 s, a leitura do PDF estoura e o Spring AI reenvia
     * o laudo (e cobra) a cada tentativa. Montado à mão para não subir o contexto inteiro.
     */
    private static ChatClient ocrAgent(String apiKey, String model, Properties config) {
        JdkClientHttpRequestFactory http = new JdkClientHttpRequestFactory();
        http.setReadTimeout(DurationStyle.detectAndParse(config.getProperty("spring.http.client.read-timeout")));
        AnthropicChatModel chatModel = AnthropicChatModel.builder()
                .anthropicApi(AnthropicApi.builder()
                        .apiKey(apiKey)
                        .restClientBuilder(RestClient.builder().requestFactory(http))
                        .build())
                // Uma retentativa só: numa avaliação, falha de rede deve parar, não multiplicar o custo.
                .retryTemplate(RetryTemplate.builder().maxAttempts(2).fixedBackoff(Duration.ofSeconds(5)).build())
                .defaultOptions(AnthropicChatOptions.builder()
                        .model(model)
                        .maxTokens(Integer.valueOf(config.getProperty("spring.ai.anthropic.chat.options.max-tokens")))
                        .temperature(Double.valueOf(config.getProperty("spring.ai.anthropic.chat.options.temperature")))
                        .build())
                .build();
        return ChatClient.builder(chatModel).build();
    }

    /**
     * O application.properties de produção, lido do disco: no classpath do teste o de
     * src/test/resources vem antes e não tem o modelo nem as opções do chat.
     */
    private static Properties applicationProperties() throws IOException {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(MAIN_PROPERTIES, StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        return properties;
    }

    private static InputStream resource(String name) {
        InputStream input = SoilReportExtractionAccuracyTest.class.getResourceAsStream(DATASET + name);
        if (input == null) {
            throw new IllegalStateException("Arquivo do dataset-ouro não encontrado: " + DATASET + name);
        }
        return input;
    }
}
