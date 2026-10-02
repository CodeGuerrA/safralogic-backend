package com.safralogic.backend.modules.reports.application.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocument;
import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocument.DocumentStep;
import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocument.DocumentValue;
import com.safralogic.backend.modules.reports.application.pdf.PdfPageWriter;

/**
 * PDF da recomendação a partir de um cálculo gravado (CALC-11): o que o agrônomo assina
 * e entrega ao produtor. Leva a fita completa e as premissas do dia do cálculo, e o
 * bloco do responsável técnico com as linhas que a Lei 5.194/1966, art. 14, exige no
 * documento técnico (título profissional e número do registro), preenchidas à mão —
 * o sistema não guarda o CREA.
 */
@Component
public class SoilCalculationPdf {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");
    private static final DateTimeFormatter GENERATED = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final float LABEL_WIDTH = 190f;
    private static final float STEP_INDENT = 16f;

    /** O que vem do cadastro (talhão, fazenda, produtor) e do login, já em texto. */
    public record Header(String producerName, String farmName, String farmLocation, String fieldName,
            String fieldArea, String crop, String issuedBy, LocalDateTime generatedAt) {
    }

    public byte[] generate(SoilCalculationDocument document, Header header) throws IOException {
        try (PDDocument pdf = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDType0Font bold = PdfPageWriter.loadBold(pdf);
            PDType0Font regular = PdfPageWriter.loadRegular(pdf);
            PdfPageWriter writer = new PdfPageWriter(pdf, bold, regular);

            // writeLine e não writeTitle: o nome do método pode passar da largura da página.
            writer.writeLine(document.methodName(), 18, bold);
            writer.writeLine("Cálculo nº " + document.id() + ", gravado em "
                    + (document.createdAt() == null ? "data não registrada" : DATE_TIME.format(document.createdAt())),
                    10, regular);
            writer.writeDivider();

            section(writer, bold, "Identificação");
            row(writer, regular, "Produtor", header.producerName());
            row(writer, regular, "Fazenda", join(header.farmName(), header.farmLocation()));
            row(writer, regular, "Talhão", join(header.fieldName(), header.fieldArea()));
            row(writer, regular, "Cultura cadastrada", header.crop());
            row(writer, regular, "Origem dos teores", document.reportOriginText());

            if (!document.results().isEmpty()) {
                section(writer, bold, "Resultado");
                for (DocumentValue value : document.results()) {
                    writer.writeRow(value.label(), withUnit(value), LABEL_WIDTH, 11, bold);
                }
            }
            if (!document.notes().isEmpty()) {
                section(writer, bold, "Observações");
                for (String note : document.notes()) {
                    writer.writeLine("• " + note, 10, regular);
                }
            }

            section(writer, bold, "Entradas");
            for (DocumentValue value : document.inputs()) {
                row(writer, regular, value.label(), withUnit(value));
            }

            section(writer, bold, "Fita de cálculo");
            writeSteps(writer, bold, regular, document.steps());

            section(writer, bold, "Método e fonte");
            row(writer, regular, "Fórmula", document.formula());
            row(writer, regular, "Fonte", document.source());

            section(writer, bold, "Premissas do método");
            writeAssumptions(writer, regular, document.assumptions());

            // O bloco de assinatura não se parte entre páginas.
            writer.keepTogether(260f);
            section(writer, bold, "Responsável técnico");
            writer.writeLine("Emitido por " + header.issuedBy() + " no SafraLogic.", 10, regular);
            writer.writeSignatureLine("Assinatura", 260f);
            writer.writeSignatureLine("Nome e título profissional", 260f);
            writer.writeSignatureLine("CREA nº / UF", 260f);
            writer.writeSignatureLine("ART nº (se houver)", 260f);
            writer.writeSignatureLine("Local e data", 260f);
            writer.writeSpacing(14);
            writer.writeLine("Lei 5.194/1966, art. 14: o documento técnico traz a assinatura, o título profissional "
                    + "e o número do registro de quem o subscreve.", 8, regular);

            writer.finish();
            PdfPageWriter.writeFooters(pdf, regular, GENERATED.format(header.generatedAt()));
            pdf.save(out);
            return out.toByteArray();
        }
    }

    private void writeSteps(PdfPageWriter writer, PDType0Font bold, PDType0Font regular, List<DocumentStep> steps)
            throws IOException {
        if (steps.isEmpty()) {
            writer.writeLine("Este cálculo não tem fita gravada.", 10, regular);
            return;
        }
        int number = 1;
        for (DocumentStep step : steps) {
            String result = step.result() == null ? "" : ": " + withUnit(step.result(), step.unit());
            writer.writeSpacing(3);
            writer.writeLine(number++ + ". " + step.label() + result, 10, bold);
            writer.writeLine("Fórmula: " + step.formula(), 9, regular, STEP_INDENT);
            writer.writeLine("Com os números: " + step.substitution(), 9, regular, STEP_INDENT);
            if (step.reference() != null) {
                writer.writeLine("Fonte: " + step.reference(), 9, regular, STEP_INDENT);
            }
        }
    }

    private void writeAssumptions(PdfPageWriter writer, PDType0Font regular, List<String> assumptions)
            throws IOException {
        if (assumptions == null) {
            // Gravado antes da CALC-11: as premissas de hoje podem não ser as do dia do cálculo.
            writer.writeLine("Não registradas neste cálculo (gravado antes de o sistema guardar as premissas).",
                    10, regular);
            return;
        }
        for (String assumption : assumptions) {
            writer.writeLine("• " + assumption, 10, regular);
        }
    }

    private static void section(PdfPageWriter writer, PDType0Font bold, String title) throws IOException {
        writer.writeSpacing(10);
        writer.writeLine(title, 13, bold);
        writer.writeSpacing(2);
    }

    private static void row(PdfPageWriter writer, PDType0Font regular, String label, String value)
            throws IOException {
        writer.writeRow(label, value == null || value.isBlank() ? "não informado" : value, LABEL_WIDTH, 10, regular);
    }

    private static String withUnit(DocumentValue value) {
        return withUnit(value.value(), value.unit());
    }

    /** "1,10 t/ha"; o % encosta no número, como no visor ("100%"). */
    private static String withUnit(String value, String unit) {
        if (unit == null || unit.isBlank()) {
            return value;
        }
        return unit.startsWith("%") ? value + unit : value + " " + unit;
    }

    private static String join(String first, String second) {
        if (second == null || second.isBlank()) {
            return first;
        }
        return first == null || first.isBlank() ? second : first + ", " + second;
    }
}
