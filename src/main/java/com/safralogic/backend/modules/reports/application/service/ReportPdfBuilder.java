package com.safralogic.backend.modules.reports.application.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.domain.dto.SeasonResult;
import com.safralogic.backend.modules.zarc.domain.dto.PlantingEvaluation;
import com.safralogic.backend.modules.zarc.domain.dto.ZarcSeasonPlan;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingEvaluationStatus;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.reports.domain.dto.AiReportResponseDTO;
import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.application.pdf.PdfPageWriter;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.modules.storage.domain.port.StorageReadPort;
import com.safralogic.backend.modules.visit.domain.entity.Visit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Desenha o PDF do relatório, com ou sem a síntese da IA, a partir de dados que o ReportDataLoader já
 * conferiu como do usuário. Não consulta módulo nenhum: só lê as fotos no storage.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportPdfBuilder {

    /** Altura máxima de uma foto embutida, para não estourar a página. */
    private static final float MAX_PHOTO_HEIGHT = 300f;

    private static final DateTimeFormatter GENERATED_AT_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    private final StorageReadPort storageReadPort;
    private final Clock clock;

    /** Um evento da linha do tempo da safra: visita ou manejo, na mesma régua. */
    private record TimelineEntry(LocalDate date, String label, String detail) {
    }

    public byte[] buildReport(GenerateReportDomainRequest request, ReportData data) throws IOException {
        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream baos = new ByteArrayOutputStream()) {

            PDType0Font bold = PdfPageWriter.loadBold(document);
            PDType0Font regular = PdfPageWriter.loadRegular(document);
            PdfPageWriter pw = new PdfPageWriter(document, bold, regular);

            String generatedAt = LocalDateTime.now(clock).format(GENERATED_AT_FORMAT);

            pw.writeTitle("SafraLogic — Relatório Técnico", 20);
            pw.writeLine(reportTypeLabel(request.getType()), 12, regular);
            pw.writeLine("Gerado em: " + generatedAt, 10, regular);
            pw.writeDivider();

            writeIdentification(pw, data, request, bold, regular);
            writeExecutiveSummary(pw, data, bold, regular);

            switch (request.getType()) {
                case VISIT -> writeVisitSection(document, pw, data, bold, regular);
                case MANAGEMENT -> writeOperationSection(pw, data, bold, regular);
                case FULL_SEASON -> writeSeasonSection(pw, data, bold, regular);
            }

            writeObservation(pw, request.getObservation(), bold, regular);

            pw.finish();
            PdfPageWriter.writeFooters(document, regular, generatedAt);

            document.save(baos);
            return baos.toByteArray();
        }
    }

    /** O relatório com a síntese da IA: cabeçalho e identificação do sem IA, seções do modelo no corpo. */
    public byte[] buildAiReport(GenerateReportDomainRequest request, ReportData data, AiReportResponseDTO aiData)
            throws IOException {
        Set<String> ownedPhotoKeys = data.visits().stream()
                .flatMap(visit -> visit.getPhotos().stream())
                .collect(Collectors.toSet());

        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream baos = new ByteArrayOutputStream()) {

            PDType0Font bold = PdfPageWriter.loadBold(document);
            PDType0Font regular = PdfPageWriter.loadRegular(document);
            PdfPageWriter pw = new PdfPageWriter(document, bold, regular);

            String generatedAt = LocalDateTime.now(clock).format(GENERATED_AT_FORMAT);

            // Cabeçalho e identificação são os do relatório sem IA: tipo, produtor, talhões, safra e período.
            pw.writeTitle("Relatório Agronômico", 22);
            pw.writeLine(reportTypeLabel(request.getType()), 12, regular);
            pw.writeLine("Gerado em: " + generatedAt, 10, regular);
            pw.writeDivider();
            writeIdentification(pw, data, request, bold, regular);

            // Seções da IA
            pw.writeSection("Resumo da Propriedade", aiData.getFarmSummary());
            pw.writeSection("Análise do Ciclo", aiData.getCycleAnalysis());
            pw.writeSection("Destaques das Visitas Técnicas", aiData.getVisitHighlights());

            // Fotos inline após as visitas técnicas
            List<String> imagePaths = aiData.getImagePaths();
            if (imagePaths != null && !imagePaths.isEmpty()) {
                pw.writeSpacing(6);
                for (String objectKey : imagePaths) {
                    // A chave vem da resposta do modelo, que leu texto livre: só vale foto de visita do dono.
                    if (!ownedPhotoKeys.contains(objectKey)) {
                        log.warn("Imagem da IA descartada: a chave não pertence às visitas do relatório. objectKey={}",
                                objectKey);
                        continue;
                    }
                    embedPhoto(document, pw, objectKey, 8);
                }
            }

            pw.writeSection("Insights de Operações", aiData.getOperationInsights());
            pw.writeSection("Recomendações", aiData.getRecommendations());

            writeObservation(pw, request.getObservation(), bold, regular);

            pw.finish();
            PdfPageWriter.writeFooters(document, regular, generatedAt);
            document.save(baos);
            return baos.toByteArray();
        }
    }

    // -------------------------------------------------------------------------
    // Seções
    // -------------------------------------------------------------------------

    private void writeIdentification(PdfPageWriter pw, ReportData data, GenerateReportDomainRequest request,
            PDType0Font bold, PDType0Font regular) throws IOException {
        pw.writeLine("Identificação", 13, bold);
        pw.writeSpacing(2);
        pw.writeLine("Produtor: " + (data.producer() != null ? data.producer().getName() : "Não informado"),
                10, regular);
        pw.writeLine("Fazenda: " + data.farm().getName()
                + " (" + data.farm().getCity() + "/" + data.farm().getState() + ")", 10, regular);
        pw.writeLine("Talhões: " + fieldNames(data.fields()), 10, regular);
        pw.writeLine("Safra: " + cycleLabel(data.cycle()), 10, regular);
        pw.writeLine("Período: " + periodLabel(request), 10, regular);
        pw.writeSpacing(6);
    }

    private void writeExecutiveSummary(PdfPageWriter pw, ReportData data, PDType0Font bold, PDType0Font regular)
            throws IOException {
        pw.writeLine("Resumo Executivo", 13, bold);
        pw.writeSpacing(2);
        pw.writeLine("• Visitas técnicas consideradas: " + data.visits().size(), 10, regular);
        pw.writeLine("• Manejos considerados: " + data.operations().size(), 10, regular);
        pw.writeLine("• Área total dos talhões: " + totalArea(data.fields()) + " ha", 10, regular);
        pw.writeSpacing(6);
    }

    private void writeVisitSection(PDDocument document, PdfPageWriter pw, ReportData data,
            PDType0Font bold, PDType0Font regular) throws IOException {
        pw.writeLine("Visitas Técnicas", 14, bold);
        pw.writeSpacing(4);

        if (data.visits().isEmpty()) {
            pw.writeLine("Nenhuma visita encontrada para o período selecionado.", 10, regular);
            return;
        }

        for (Visit visit : data.visits()) {
            pw.writeSpacing(4);
            pw.writeLine(defaultText(visit.getTitle(), "Visita sem título"), 11, bold);
            pw.writeLine("Data: " + formatDate(visit.getDate()), 10, regular);
            pw.writeLine("Diagnóstico: " + defaultText(visit.getDiagnosis(), "Não informado"), 10, regular);
            pw.writeLine("Observações: " + defaultText(visit.getActivities(), "Sem observações."), 10, regular);
            pw.writeLine("Próximas etapas: " + defaultText(visit.getNextSteps(), "Não informado."), 10, regular);
            writeVisitPhotos(document, pw, visit, regular);
        }
    }

    /**
     * Visit.fotos guarda um array JSON de objectKeys do storage (ver
     * UploadVisitPhotoService). Falha ao ler uma foto não derruba o relatório: o
     * documento sai sem ela e o motivo vai para o log — um laudo sem uma imagem
     * ainda serve, um erro 500 no meio da geração não.
     */
    private void writeVisitPhotos(PDDocument document, PdfPageWriter pw, Visit visit, PDType0Font regular)
            throws IOException {
        List<String> objectKeys = visit.getPhotos();

        if (objectKeys.isEmpty()) {
            pw.writeLine("Fotos: nenhuma registrada.", 10, regular);
            return;
        }

        pw.writeLine("Fotos (" + objectKeys.size() + "):", 10, regular);
        for (String objectKey : objectKeys) {
            embedPhoto(document, pw, objectKey, 6);
        }
    }

    /** Lê a foto no storage e a embute escalada ao teto de largura e altura; falha vai para o log, não para o PDF. */
    private void embedPhoto(PDDocument document, PdfPageWriter pw, String objectKey, float spacingAfter) {
        try (InputStream imageStream = storageReadPort.getObject(objectKey)) {
            PDImageXObject image = PDImageXObject.createFromByteArray(
                    document, imageStream.readAllBytes(), objectKey);
            float scale = Math.min(PdfPageWriter.CONTENT_WIDTH / image.getWidth(), MAX_PHOTO_HEIGHT / image.getHeight());
            pw.writeImage(document, image, image.getWidth() * scale, image.getHeight() * scale);
            pw.writeSpacing(spacingAfter);
        } catch (Exception e) {
            log.warn("Não foi possível embutir foto no relatório: objectKey={}, erro={}",
                    objectKey, e.getMessage());
        }
    }

    private void writeOperationSection(PdfPageWriter pw, ReportData data, PDType0Font bold, PDType0Font regular)
            throws IOException {
        pw.writeLine("Manejos", 14, bold);
        pw.writeSpacing(4);

        if (data.operations().isEmpty()) {
            pw.writeLine("Nenhum manejo encontrado para o período selecionado.", 10, regular);
            return;
        }

        for (Operation operation : data.operations()) {
            pw.writeSpacing(4);
            pw.writeLine(operation.getType() != null ? operation.getType().getDescription() : "Manejo sem tipo", 11, bold);
            pw.writeLine("Data: " + formatDate(operation.getDate()), 10, regular);
            pw.writeLine("Produto: " + defaultText(operation.getProductDescription(), "-"), 10, regular);
            pw.writeLine("Dosagem: " + defaultText(operation.getDosage(), "-"), 10, regular);
            pw.writeLine("Operador: " + defaultText(operation.getOperator(), "-"), 10, regular);
            pw.writeLine("Equipamento: " + defaultText(operation.getEquipment(), "-"), 10, regular);
        }
    }

    private void writeSeasonSection(PdfPageWriter pw, ReportData data, PDType0Font bold, PDType0Font regular)
            throws IOException {
        pw.writeLine("Linha do Tempo da Safra", 14, bold);
        pw.writeSpacing(4);

        List<TimelineEntry> timeline = buildTimeline(data);
        if (timeline.isEmpty()) {
            pw.writeLine("Nenhum evento encontrado para o período selecionado.", 10, regular);
        } else {
            for (TimelineEntry entry : timeline) {
                pw.writeLine(formatDate(entry.date()) + " — " + entry.label() + ": " + entry.detail(), 10, regular);
            }
        }

        pw.writeSpacing(8);
        pw.writeLine("Resultados", 13, bold);
        pw.writeSpacing(2);
        pw.writeLine("• Visitas técnicas na safra: " + data.visits().size(), 10, regular);
        pw.writeLine("• Manejos na safra: " + data.operations().size(), 10, regular);
        writeSeasonEconomics(pw, data.seasonResult(), data, regular);
        writeZarcSection(pw, data, bold, regular);
    }

    /**
     * O plano de plantio da safra contra o zoneamento, um dado por linha. O decêndio, o risco, o nível de manejo e a
     * portaria valem para o plantio lançado quando há, e para o previsto quando não há. Sem plano nem plantio, a
     * seção diz isso numa linha.
     */
    private void writeZarcSection(PdfPageWriter pw, ReportData data, PDType0Font bold, PDType0Font regular)
            throws IOException {
        pw.writeSpacing(8);
        pw.writeLine("Zoneamento (ZARC)", 13, bold);
        pw.writeSpacing(2);

        ZarcSeasonPlan plan = data.zarcPlan();
        LocalDate launched = data.launchedPlantingDate();
        if (plan == null) {
            if (launched == null) {
                pw.writeLine("A safra não tem plano de plantio do ZARC.", 10, regular);
                return;
            }
            writeZarcRow(pw, "Plantio lançado", formatDate(launched), regular);
            pw.writeLine("Sem plano do ZARC, o plantio não foi conferido com a janela.", 10, regular);
            return;
        }

        writeZarcRow(pw, "Grupo da cultivar", plan.cultivarCycleLabel(), regular);
        writeZarcRow(pw, "Plantio previsto", formatDate(plan.plannedPlantingDate()), regular);
        if (launched != null) {
            writeZarcRow(pw, "Plantio lançado", formatDate(launched), regular);
        }
        PlantingEvaluation evaluation = plan.evaluation();
        if (evaluation.decendio() == null) {
            writeZarcRow(pw, "Risco", "Sem janela do ZARC para o talhão", regular);
            return;
        }
        writeZarcRow(pw, "Decêndio", evaluation.decendio() + "º do ano", regular);
        writeZarcRow(pw, "Risco",
                evaluation.status() == PlantingEvaluationStatus.OUT_OF_WINDOW ? "Fora da janela"
                        : evaluation.riskPercent() + "%",
                regular);
        if (evaluation.managementLevel() != null) {
            writeZarcRow(pw, "Nível de manejo",
                    "NM" + evaluation.managementLevel() + (evaluation.managementLevelAssumed() ? " (assumido)" : ""),
                    regular);
        }
        writeZarcRow(pw, "Portaria", ordinanceLabel(evaluation.ordinance()), regular);
    }

    /** Código da tábua do MAPA ("Port.398_de_11-11-2026"), legível no PDF como na tela. */
    private static final Pattern MAPA_ORDINANCE = Pattern.compile("^Port\\.(\\d+)_de_(\\d{2})-(\\d{2})-(\\d{4})$");

    /**
     * "Port.398_de_11-11-2026" vira "Portaria 398, de 11/11/2026", a mesma escrita da janela na tela
     * (front: src/features/zarc/janela.ts, portariaEscrita). Outro formato sai como veio.
     */
    static String ordinanceLabel(String ordinance) {
        if (ordinance == null || ordinance.isBlank()) {
            return "—";
        }
        Matcher matcher = MAPA_ORDINANCE.matcher(ordinance);
        if (!matcher.matches()) {
            return ordinance;
        }
        return "Portaria %d, de %s/%s/%s".formatted(Integer.parseInt(matcher.group(1)),
                matcher.group(2), matcher.group(3), matcher.group(4));
    }

    private static void writeZarcRow(PdfPageWriter pw, String label, String value, PDType0Font regular)
            throws IOException {
        pw.writeRow(label, value, 130f, 10, regular);
    }

    /**
     * Colheita e custo lançados, um dado por linha; só sai a linha cujo valor existe. Sem colheita, fica a
     * produtividade estimada das operações, como antes.
     */
    private void writeSeasonEconomics(PdfPageWriter pw, SeasonResult result, ReportData data, PDType0Font regular)
            throws IOException {
        if (result == null || result.productivityBagsPerHectare() == null) {
            pw.writeLine("• Produtividade estimada: " + estimatedYield(data), 10, regular);
        } else {
            pw.writeLine("• Produtividade colhida: " + decimal(result.productivityBagsPerHectare()) + " sc/ha", 10,
                    regular);
        }
        if (result == null) {
            return;
        }
        List<String> lines = new ArrayList<>();
        addMoney(lines, "Custo da safra", result.totalCost());
        addMoney(lines, "Custo por hectare", result.costPerHectare());
        addAccountArea(lines, result, data);
        if (result.totalCost() != null && result.operationsWithoutCost() > 0) {
            lines.add("Operações sem custo: " + result.operationsWithoutCost());
        }
        addMoney(lines, "Custo por saca", result.costPerBag());
        addMoney(lines, "Receita bruta", result.grossRevenue());
        addMoney(lines, "Lucro operacional", result.operationalProfit());
        if (result.profitabilityPercent() != null) {
            lines.add("Lucratividade: " + decimal(result.profitabilityPercent()) + "%");
        }
        if (result.breakEvenBagsPerHectare() != null) {
            lines.add("Ponto de equilíbrio: " + decimal(result.breakEvenBagsPerHectare()) + " sc/ha");
        }
        for (String line : lines) {
            pw.writeLine("• " + line, 10, regular);
        }
        if (!lines.isEmpty()) {
            pw.writeSpacing(2);
            pw.writeLine("Fórmulas: Embrapa Soja, Circular Técnica 102 (Hirakuri, 2013).", 8, regular);
        }
    }

    /** A base das contas por hectare: a área colhida lançada na colheita ou, sem ela, a do talhão (como o cálculo). */
    private static void addAccountArea(List<String> lines, SeasonResult result, ReportData data) {
        // A linha explica o custo por hectare: sem ele impresso, ela não diz nada.
        if (result.costPerHectare() == null || result.areaHectares() == null) {
            return;
        }
        boolean harvested = data.cycle() != null && data.cycle().getHarvestedAreaHectares() != null;
        lines.add("Área da conta: " + hectares(result.areaHectares()) + (harvested ? " ha colhidos" : " ha do talhão"));
    }

    /** 120.50 vira "120,5" e 100.00 vira "100": hectare sem casa que não diz nada. */
    private static String hectares(BigDecimal value) {
        DecimalFormat format = new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(PT_BR));
        format.setRoundingMode(RoundingMode.HALF_EVEN);
        return format.format(value);
    }

    private static void addMoney(List<String> lines, String label, BigDecimal value) {
        if (value != null) {
            lines.add(label + ": R$ " + decimal(value));
        }
    }

    /** 15339.5 vira "15.339,50": o PDF fala português, e a fonte embutida não precisa do espaço inseparável. */
    private static String decimal(BigDecimal value) {
        DecimalFormat format = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(PT_BR));
        format.setRoundingMode(RoundingMode.HALF_EVEN);
        return format.format(value);
    }

    /** Visitas e manejos na mesma linha do tempo, em ordem cronológica crescente. */
    private List<TimelineEntry> buildTimeline(ReportData data) {
        List<TimelineEntry> timeline = new ArrayList<>();

        for (Visit visit : data.visits()) {
            timeline.add(new TimelineEntry(visit.getDate(), "Visita Técnica",
                    defaultText(visit.getTitle(), "Visita sem título")));
        }
        for (Operation operation : data.operations()) {
            timeline.add(new TimelineEntry(operation.getDate(), "Manejo",
                    operation.getType() != null ? operation.getType().getDescription() : "Manejo sem tipo"));
        }

        timeline.sort(Comparator.comparing(TimelineEntry::date, Comparator.nullsLast(Comparator.naturalOrder())));
        return timeline;
    }

    private void writeObservation(PdfPageWriter pw, String observation, PDType0Font bold, PDType0Font regular)
            throws IOException {
        if (observation == null || observation.isBlank()) {
            return;
        }
        pw.writeSpacing(10);
        pw.writeLine("Observação adicional", 13, bold);
        pw.writeSpacing(2);
        pw.writeLine(observation, 10, regular);
    }

    // -------------------------------------------------------------------------
    // Formatação
    // -------------------------------------------------------------------------

    private String reportTypeLabel(ReportType type) {
        return type.getLabel();
    }

    private String fieldNames(List<Field> fields) {
        return fields.stream()
                .map(Field::getIdentification)
                .reduce((a, b) -> a + ", " + b)
                .orElse("Nenhum talhão encontrado");
    }

    private String cycleLabel(Cycle cycle) {
        if (cycle == null) {
            return "Não aplicável";
        }
        return cycle.getName() + (cycle.getCulture() != null ? " [" + cycle.getCulture() + "]" : "");
    }

    private String periodLabel(GenerateReportDomainRequest request) {
        LocalDate start = request.getPeriodStart();
        LocalDate end = request.getPeriodEnd();

        if (start == null && end == null) {
            // Sem recorte de datas, o conteúdo é tudo que existe no escopo. Dizer
            // "ciclo completo" quando não há ciclo seria mentira no documento.
            return request.getCycleId() != null ? "Ciclo completo" : "Histórico completo do talhão";
        }
        return formatDate(start) + " até " + formatDate(end);
    }

    private String totalArea(List<Field> fields) {
        return fields.stream()
                .map(Field::getArea)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .toPlainString();
    }

    private String estimatedYield(ReportData data) {
        return data.operations().stream()
                .map(Operation::getEstimatedYield)
                .filter(Objects::nonNull)
                .findFirst()
                .map(BigDecimal::toPlainString)
                .orElse("Não informado");
    }

    private String formatDate(LocalDate date) {
        return date == null ? "Sem data" : date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }

    private String defaultText(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value;
    }
}
