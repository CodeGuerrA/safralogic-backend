package com.safralogic.backend.modules.soilanalysis.infrastructure.pdf.redaction;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.geom.Rectangle2D;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.TextPosition;
import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.producer.application.validator.DocumentNumberValidator;
import com.safralogic.backend.modules.soilanalysis.domain.model.PersonalDataTerms;
import com.safralogic.backend.modules.soilanalysis.domain.model.RedactedSoilReport;
import com.safralogic.backend.modules.soilanalysis.infrastructure.pdf.PdfNormalizer;
import com.safralogic.backend.modules.soilanalysis.infrastructure.pdf.redaction.PageTextCollector.PageText;

import jakarta.validation.Validation;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * A redação sobre os laudos do dataset-ouro (src/test/resources/soil-reports), sem chamar o modelo: quantos achados
 * cada laudo tem, quais páginas viram imagem e se alguma caixa cobriu, por engano, texto que não era o achado —
 * sobretudo número, que pode ser um teor (pH, P, K, V%). O resumo fica em target/soil-report-redaction/relatorio.md.
 */
class SoilReportRedactionDatasetTest {

    private static final String DATASET = "/soil-reports/";
    private static final Path REPORT = Path.of("target", "soil-report-redaction", "relatorio.md");
    private static final ObjectMapper JSON = JsonMapper.builder().build();

    private final PersonalDataDetector detector = new PersonalDataDetector(
            new DocumentNumberValidator(Validation.buildDefaultValidatorFactory().getValidator()));
    private final PdfBoxSoilReportRedactionAdapter adapter = new PdfBoxSoilReportRedactionAdapter(
            new PdfNormalizer(), detector);

    private record Case(String id, String pdf, String expected, List<String> covers, List<String> knownPeople,
            List<String> knownPlaces) {

        PersonalDataTerms terms() {
            return PersonalDataTerms.of(knownPeople == null ? List.of() : knownPeople,
                    knownPlaces == null ? List.of() : knownPlaces);
        }
    }

    private record Manifest(List<Case> cases) {
    }

    /**
     * @param characters texto que não era achado e cuja caixa cheia (com a faixa das descendentes) encosta numa caixa
     *                   de achado: no laudo apertado, é a linha de cima ou de baixo perdendo a ponta do "g" ou da vírgula
     * @param digits     algarismos cuja tinta (linha de base até 0,7 em) ficou embaixo de uma caixa: valor perdido
     */
    private record Collateral(String characters, long digits) {
    }

    @Test
    void datasetReports_areRedactedWithoutCoveringAnyAnalyticalNumber() throws IOException {
        StringBuilder markdown = new StringBuilder("# Redação dos laudos do dataset-ouro\n\n"
                + "| Laudo | Páginas | Achados por tipo | Páginas trocadas por imagem | Páginas sem texto "
                + "| Vizinhos com a caixa encostando | Algarismos com tinta coberta |\n|---|---|---|---|---|---|---|\n");
        long digitsCovered = 0;
        for (Case report : JSON.readValue(resource("manifest.json"), Manifest.class).cases()) {
            byte[] pdf = resource(report.pdf()).readAllBytes();

            RedactedSoilReport result = adapter.redact(pdf, report.terms());
            Collateral collateral = collateral(pdf, report.terms());
            digitsCovered += collateral.digits();

            markdown.append("| ").append(report.id()).append(" | ").append(result.pageCount()).append(" | ")
                    .append(result.findingsByKind()).append(" | ").append(result.redactedPages()).append(" | ")
                    .append(result.pagesWithoutText()).append(" | `").append(collateral.characters()).append("` | ")
                    .append(collateral.digits()).append(" |\n");
            System.out.printf("REDACAO %s: paginas=%d achados=%s trocadas=%s semTexto=%s colateral=[%s] digitos=%d%n",
                    report.id(), result.pageCount(), result.findingsByKind(), result.redactedPages(),
                    result.pagesWithoutText(), collateral.characters(), collateral.digits());
        }
        Files.createDirectories(REPORT.getParent());
        Files.writeString(REPORT, markdown, StandardCharsets.UTF_8);

        assertThat(digitsCovered).as("dígitos de valor analítico cobertos por engano (veja %s)", REPORT).isZero();
    }

    /**
     * Refaz o plano da redação sobre o original: toda letra que não faz parte de um achado e cuja caixa encosta na
     * caixa (com folga) de um achado da mesma página é cobertura colateral.
     */
    private Collateral collateral(byte[] pdf, PersonalDataTerms terms) throws IOException {
        StringBuilder characters = new StringBuilder();
        long digits = 0;
        try (PDDocument document = Loader.loadPDF(new PdfNormalizer().normalize(pdf))) {
            for (PageText page : PageTextCollector.collect(document)) {
                Set<TextPosition> found = Collections.newSetFromMap(new IdentityHashMap<>());
                List<Rectangle2D> boxes = new ArrayList<>();
                for (PersonalDataDetector.Match match : detector.find(page.text(), terms)) {
                    for (TextPosition glyph : page.glyphs().subList(match.start(), match.end())) {
                        if (glyph != null && found.add(glyph)) {
                            Rectangle2D box = GlyphBounds.displayBox(glyph, document.getPage(page.pageIndex()));
                            double pad = PdfBoxSoilReportRedactionAdapter.PADDING;
                            boxes.add(new Rectangle2D.Double(box.getX() - pad, box.getY() - pad,
                                    box.getWidth() + 2 * pad, box.getHeight() + 2 * pad));
                        }
                    }
                }
                Map<TextPosition, Boolean> seen = new IdentityHashMap<>();
                for (TextPosition glyph : page.glyphs()) {
                    if (glyph == null || found.contains(glyph) || seen.put(glyph, true) != null) {
                        continue;
                    }
                    Rectangle2D box = GlyphBounds.displayBox(glyph, document.getPage(page.pageIndex()));
                    if (boxes.stream().anyMatch(cover -> cover.intersects(box))) {
                        characters.append(glyph.getUnicode());
                    }
                    // Onde o número tem tinta: da linha de base até a altura do algarismo (0,7 em na Helvetica).
                    Rectangle2D ink = GlyphBounds.displayBox(glyph, document.getPage(page.pageIndex()), 0f, 0.7f);
                    if (boxes.stream().anyMatch(cover -> cover.intersects(ink))) {
                        digits += glyph.getUnicode().chars().filter(Character::isDigit).count();
                    }
                }
            }
        }
        return new Collateral(characters.toString(), digits);
    }

    private static InputStream resource(String name) {
        InputStream input = SoilReportRedactionDatasetTest.class.getResourceAsStream(DATASET + name);
        if (input == null) {
            throw new IllegalStateException("Arquivo do dataset-ouro não encontrado: " + DATASET + name);
        }
        return input;
    }
}
