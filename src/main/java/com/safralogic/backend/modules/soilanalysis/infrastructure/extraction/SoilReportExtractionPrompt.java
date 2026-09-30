package com.safralogic.backend.modules.soilanalysis.infrastructure.extraction;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * O prompt de sistema da leitura do laudo, versionado em src/main/resources/prompts (EXT-06). O
 * cabeçalho do arquivo (changelog, até a linha "---") é documentação e não vai ao modelo. O
 * ChatClient renderiza o texto como StringTemplate: uma chave no arquivo viraria variável e
 * quebraria a chamada, então o carregador recusa o arquivo que tiver uma.
 */
public final class SoilReportExtractionPrompt {

    /** A versão em uso; muda junto com o nome do arquivo. */
    public static final String VERSION = "v2";
    private static final String RESOURCE = "/prompts/soil-report-extraction-" + VERSION + ".st";
    private static final String HEADER_END = "\n---\n";

    private final String text;

    private SoilReportExtractionPrompt(String text) {
        this.text = text;
    }

    public static SoilReportExtractionPrompt load() {
        try (InputStream input = SoilReportExtractionPrompt.class.getResourceAsStream(RESOURCE)) {
            if (input == null) {
                throw new IllegalStateException("Prompt da leitura do laudo não encontrado: " + RESOURCE);
            }
            String file = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            int headerEnd = file.indexOf(HEADER_END);
            String body = (headerEnd < 0 ? file : file.substring(headerEnd + HEADER_END.length())).strip();
            if (body.indexOf('{') >= 0 || body.indexOf('}') >= 0) {
                throw new IllegalStateException("O prompt " + RESOURCE + " tem chave: o StringTemplate a trataria "
                        + "como variável.");
            }
            return new SoilReportExtractionPrompt(body);
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível ler o prompt " + RESOURCE, e);
        }
    }

    public String text() {
        return text;
    }
}
