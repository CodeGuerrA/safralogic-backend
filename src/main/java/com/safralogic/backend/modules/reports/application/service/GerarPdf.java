package com.safralogic.backend.modules.reports.application.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.cycle.application.facade.CycleModuleFacade;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.application.facade.OperationModuleFacade;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.producer.application.facade.ProducerModuleFacade;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.reports.api.dto.AiReportResponseDTO;
import com.safralogic.backend.modules.reports.api.dto.ReportRequestDTO;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.modules.storage.domain.port.StorageReadPort;
import com.safralogic.backend.modules.visit.application.facade.VisitModuleFacade;
import com.safralogic.backend.modules.visit.domain.entity.Visit;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class GerarPdf {

    private static final String FONT_REGULAR = "/fonts/LiberationSans-Regular.ttf";
    private static final String FONT_BOLD = "/fonts/LiberationSans-Bold.ttf";

    private static final float PAGE_WIDTH = PDRectangle.A4.getWidth();
    private static final float PAGE_HEIGHT = PDRectangle.A4.getHeight();
    private static final float MARGIN = 50f;
    private static final float CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN;
    private static final float TOP_Y = PAGE_HEIGHT - MARGIN;
    private static final float BOTTOM_Y = MARGIN + 30f;

    /** Rodapé: linha e texto ficam abaixo de BOTTOM_Y, fora da área de conteúdo. */
    private static final float FOOTER_LINE_Y = MARGIN + 18f;
    private static final float FOOTER_TEXT_Y = MARGIN + 6f;

    /**
     * Paginação da carga de dados. Não é um teto de conteúdo: o laço percorre
     * todas as páginas até acabar. MAX_PAGES existe só como freio contra laço
     * infinito, e quando ele corta o fato é logado — relatório truncado em
     * silêncio é documento falso.
     */
    private static final int FETCH_PAGE_SIZE = 200;
    private static final int MAX_FETCH_PAGES = 25;

    /** Altura máxima de uma foto embutida, para não estourar a página. */
    private static final float MAX_PHOTO_HEIGHT = 300f;

    private final FarmModuleFacade farmFacade;
    private final FieldModuleFacade fieldFacade;
    private final CycleModuleFacade cycleFacade;
    private final ProducerModuleFacade producerFacade;
    private final VisitModuleFacade visitFacade;
    private final OperationModuleFacade operationFacade;
    private final StorageReadPort storageReadPort;
    private final ObjectMapper objectMapper;

    public GerarPdf(FarmModuleFacade farmFacade, FieldModuleFacade fieldFacade, CycleModuleFacade cycleFacade,
            ProducerModuleFacade producerFacade, VisitModuleFacade visitFacade,
            OperationModuleFacade operationFacade, StorageReadPort storageReadPort, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.farmFacade = farmFacade;
        this.fieldFacade = fieldFacade;
        this.cycleFacade = cycleFacade;
        this.producerFacade = producerFacade;
        this.visitFacade = visitFacade;
        this.operationFacade = operationFacade;
        this.storageReadPort = storageReadPort;
    }

    // -------------------------------------------------------------------------
    // Página de teste
    // -------------------------------------------------------------------------

    public byte[] gerarPdfExemplo() throws IOException {
        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream baos = new ByteArrayOutputStream()) {

            PDType0Font bold = PDType0Font.load(document, getClass().getResourceAsStream(FONT_BOLD));
            PDType0Font regular = PDType0Font.load(document, getClass().getResourceAsStream(FONT_REGULAR));
            PageWriter pw = new PageWriter(document, bold, regular);

            pw.writeTitle("Relatório de Teste", 20);
            pw.writeLine("Este é um PDF de teste gerado pelo SafraLogic.", 12, regular);

            pw.finish();
            document.save(baos);
            return baos.toByteArray();
        }
    }

    public byte[] gerarPdfRelatorio(ReportRequestDTO request, String userId) throws IOException {
        ReportData data = loadReportData(request, userId);

        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream baos = new ByteArrayOutputStream()) {

            PDType0Font bold = PDType0Font.load(document, getClass().getResourceAsStream(FONT_BOLD));
            PDType0Font regular = PDType0Font.load(document, getClass().getResourceAsStream(FONT_REGULAR));
            PageWriter pw = new PageWriter(document, bold, regular);

            String generatedAt = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));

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
            writeFooters(document, regular, generatedAt);

            document.save(baos);
            return baos.toByteArray();
        }
    }

    // -------------------------------------------------------------------------
    // Carga de dados do relatório sem IA
    // -------------------------------------------------------------------------

    /** Dados já consolidados e filtrados que alimentam o PDF. */
    private record ReportData(
            Farm farm,
            Producer producer,
            Cycle cycle,
            List<Field> fields,
            List<Visit> visits,
            List<Operation> operations) {
    }

    /** Um evento da linha do tempo da safra: visita ou manejo, na mesma régua. */
    private record TimelineEntry(LocalDate date, String label, String detail) {
    }

    private ReportData loadReportData(ReportRequestDTO request, String userId) {
        Farm farm = farmFacade.findFarmById(request.getFarmId(), userId);

        Producer producer = farm.getProducerId() == null
                ? null
                : producerFacade.findProducerById(farm.getProducerId(), userId);

        List<Long> requestedFieldIds = request.getFieldIds();

        // Uma consulta para os talhões da fazenda em vez de uma por id: o
        // findFieldById dentro do stream era N+1 e disparava 30 idas ao banco
        // para 30 talhões, antes de desenhar a primeira linha do PDF.
        List<Field> fields = fetchAllPages(
                pageable -> fieldFacade.listFields(request.getFarmId(), userId, pageable), "talhões")
                .stream()
                .filter(field -> requestedFieldIds.contains(field.getId()))
                .toList();

        // A partir daqui o filtro é SEMPRE esta lista, nunca a do request.
        // listByCycle/listByField não recebem userId, então filtrar pelos ids
        // pedidos deixaria um talhão alheio passar: bastaria informar a própria
        // fazenda (que passa na checagem de dono) e o talhão e o ciclo de outro
        // usuário para imprimir as visitas dele no PDF.
        Set<Long> ownedFieldIds = fields.stream().map(Field::getId).collect(Collectors.toSet());

        Cycle cycle = loadOwnedCycle(request.getCycleId(), userId, ownedFieldIds);

        List<Visit> visits = loadVisits(request, userId, ownedFieldIds).stream()
                .filter(visit -> ownedFieldIds.contains(visit.getFieldId()))
                .filter(visit -> withinPeriod(visit.getDate(), request))
                .sorted(Comparator.comparing(Visit::getDate, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();

        List<Operation> operations = loadOperations(request, userId, ownedFieldIds).stream()
                .filter(operation -> ownedFieldIds.contains(operation.getFieldId()))
                .filter(operation -> withinPeriod(operation.getDate(), request))
                .sorted(Comparator.comparing(Operation::getDate, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();

        return new ReportData(farm, producer, cycle, fields, visits, operations);
    }

    /**
     * Carrega o ciclo só depois de confirmar que ele pertence a um talhão do
     * usuário. Falha fechada: um ciclo alheio é recusado em vez de ser ignorado
     * em silêncio, porque só um request forjado informa ciclo de outro dono — e
     * mesmo o nome e a cultura dele já seriam vazamento.
     */
    private Cycle loadOwnedCycle(Long cycleId, String userId, Set<Long> ownedFieldIds) {
        if (cycleId == null) {
            return null;
        }
        Cycle cycle = cycleFacade.findById(cycleId, userId);
        if (cycle == null || !ownedFieldIds.contains(cycle.getFieldId())) {
            throw new IllegalArgumentException("Ciclo informado não pertence aos talhões selecionados.");
        }
        return cycle;
    }

    /**
     * Com safra informada, busca pelo ciclo — já validado como pertencente aos
     * talhões do usuário. Sem safra, busca pelos talhões CONFIRMADOS como dele,
     * não pelos ids que vieram no request.
     */
    private List<Visit> loadVisits(ReportRequestDTO request, String userId, Set<Long> ownedFieldIds) {
        if (request.getCycleId() != null) {
            return fetchAllPages(pageable -> visitFacade.listByCycle(request.getCycleId(), pageable, userId),
                    "visitas");
        }
        List<Visit> visits = new ArrayList<>();
        for (Long fieldId : ownedFieldIds) {
            visits.addAll(fetchAllPages(pageable -> visitFacade.listByField(fieldId, pageable, userId), "visitas"));
        }
        return visits;
    }

    private List<Operation> loadOperations(ReportRequestDTO request, String userId, Set<Long> ownedFieldIds) {
        if (request.getCycleId() != null) {
            return fetchAllPages(pageable -> operationFacade.listByCycle(request.getCycleId(), pageable), "operações");
        }
        List<Operation> operations = new ArrayList<>();
        for (Long fieldId : ownedFieldIds) {
            operations.addAll(fetchAllPages(
                    pageable -> operationFacade.listOperationsByField(fieldId, userId, pageable), "operações"));
        }
        return operations;
    }

    /**
     * Percorre todas as páginas do repositório. O freio de MAX_FETCH_PAGES existe
     * contra laço infinito, não como teto de conteúdo — e quando ele corta, o
     * corte é logado: relatório truncado em silêncio é documento falso.
     */
    private <T> List<T> fetchAllPages(Function<Pageable, Page<T>> loader, String label) {
        List<T> all = new ArrayList<>();
        int pageNumber = 0;
        Page<T> page;

        do {
            page = loader.apply(PageRequest.of(pageNumber, FETCH_PAGE_SIZE));
            all.addAll(page.getContent());
            pageNumber++;
        } while (page.hasNext() && pageNumber < MAX_FETCH_PAGES);

        if (page.hasNext()) {
            log.warn("Relatório truncado em {} {}: freio de {} páginas atingido.", all.size(), label, MAX_FETCH_PAGES);
        }
        return all;
    }

    /**
     * Aplica o recorte de datas pedido na tela. Sem período informado, tudo entra;
     * com período, registro sem data fica de fora, porque não há como afirmar que
     * ele pertence à janela.
     */
    private boolean withinPeriod(LocalDate date, ReportRequestDTO request) {
        LocalDate start = request.getPeriodStart();
        LocalDate end = request.getPeriodEnd();

        if (start == null && end == null) {
            return true;
        }
        if (date == null) {
            return false;
        }
        if (start != null && date.isBefore(start)) {
            return false;
        }
        return end == null || !date.isAfter(end);
    }

    // -------------------------------------------------------------------------
    // Seções do relatório sem IA
    // -------------------------------------------------------------------------

    private void writeIdentification(PageWriter pw, ReportData data, ReportRequestDTO request,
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

    private void writeExecutiveSummary(PageWriter pw, ReportData data, PDType0Font bold, PDType0Font regular)
            throws IOException {
        pw.writeLine("Resumo Executivo", 13, bold);
        pw.writeSpacing(2);
        pw.writeLine("• Visitas técnicas consideradas: " + data.visits().size(), 10, regular);
        pw.writeLine("• Manejos considerados: " + data.operations().size(), 10, regular);
        pw.writeLine("• Área total dos talhões: " + totalArea(data.fields()) + " ha", 10, regular);
        pw.writeSpacing(6);
    }

    private void writeVisitSection(PDDocument document, PageWriter pw, ReportData data,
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
            pw.writeLine("Diagnóstico: " + defaultText(visit.getDiagnostico(), "Não informado"), 10, regular);
            pw.writeLine("Observações: " + defaultText(visit.getAtividades(), "Sem observações."), 10, regular);
            pw.writeLine("Próximas etapas: " + defaultText(visit.getProximasEtapas(), "Não informado."), 10, regular);
            writeVisitPhotos(document, pw, visit, regular);
        }
    }

    /**
     * Visit.fotos guarda um array JSON de objectKeys do MinIO (ver
     * UploadVisitPhotoService). Falha ao ler uma foto não derruba o relatório: o
     * documento sai sem ela e o motivo vai para o log — um laudo sem uma imagem
     * ainda serve, um erro 500 no meio da geração não.
     */
    private void writeVisitPhotos(PDDocument document, PageWriter pw, Visit visit, PDType0Font regular)
            throws IOException {
        List<String> objectKeys = parsePhotoKeys(visit);

        if (objectKeys.isEmpty()) {
            pw.writeLine("Fotos: nenhuma registrada.", 10, regular);
            return;
        }

        pw.writeLine("Fotos (" + objectKeys.size() + "):", 10, regular);
        for (String objectKey : objectKeys) {
            try (InputStream imageStream = storageReadPort.getObject(objectKey)) {
                PDImageXObject image = PDImageXObject.createFromByteArray(
                        document, imageStream.readAllBytes(), objectKey);
                float scale = Math.min(CONTENT_WIDTH / image.getWidth(), MAX_PHOTO_HEIGHT / image.getHeight());
                pw.writeImage(document, image, image.getWidth() * scale, image.getHeight() * scale);
                pw.writeSpacing(6);
            } catch (Exception e) {
                log.warn("Não foi possível embutir foto no relatório: objectKey={}, erro={}",
                        objectKey, e.getMessage());
            }
        }
    }

    private List<String> parsePhotoKeys(Visit visit) {
        String json = visit.getFotos();
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception e) {
            log.warn("Campo fotos da visita {} não é um array JSON válido: {}", visit.getId(), e.getMessage());
            return List.of();
        }
    }

    private void writeOperationSection(PageWriter pw, ReportData data, PDType0Font bold, PDType0Font regular)
            throws IOException {
        pw.writeLine("Manejos", 14, bold);
        pw.writeSpacing(4);

        if (data.operations().isEmpty()) {
            pw.writeLine("Nenhum manejo encontrado para o período selecionado.", 10, regular);
            return;
        }

        for (Operation operation : data.operations()) {
            pw.writeSpacing(4);
            pw.writeLine(operation.getType() != null ? operation.getType().name() : "Manejo sem tipo", 11, bold);
            pw.writeLine("Data: " + formatDate(operation.getDate()), 10, regular);
            pw.writeLine("Produto: " + defaultText(operation.getProductDescription(), "-"), 10, regular);
            pw.writeLine("Dosagem: " + defaultText(operation.getDosage(), "-"), 10, regular);
            pw.writeLine("Operador: " + defaultText(operation.getOperator(), "-"), 10, regular);
            pw.writeLine("Equipamento: " + defaultText(operation.getEquipment(), "-"), 10, regular);
        }
    }

    private void writeSeasonSection(PageWriter pw, ReportData data, PDType0Font bold, PDType0Font regular)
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
        pw.writeLine("• Produtividade estimada: " + estimatedYield(data), 10, regular);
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
                    operation.getType() != null ? operation.getType().name() : "Manejo sem tipo"));
        }

        timeline.sort(Comparator.comparing(TimelineEntry::date, Comparator.nullsLast(Comparator.naturalOrder())));
        return timeline;
    }

    private void writeObservation(PageWriter pw, String observation, PDType0Font bold, PDType0Font regular)
            throws IOException {
        if (observation == null || observation.isBlank()) {
            return;
        }
        pw.writeSpacing(10);
        pw.writeLine("Observação adicional", 13, bold);
        pw.writeSpacing(2);
        pw.writeLine(observation, 10, regular);
    }

    /**
     * Rodapé com "Página X de N", escrito só depois que o documento fecha — o
     * total de páginas não existe antes disso. AppendMode.APPEND com resetContext
     * isola o rodapé do estado gráfico deixado pelo conteúdo da página.
     */
    private void writeFooters(PDDocument document, PDType0Font regular, String generatedAt) throws IOException {
        int totalPages = document.getNumberOfPages();

        for (int index = 0; index < totalPages; index++) {
            PDPage page = document.getPage(index);

            try (PDPageContentStream footer = new PDPageContentStream(
                    document, page, PDPageContentStream.AppendMode.APPEND, true, true)) {

                footer.setLineWidth(0.5f);
                footer.moveTo(MARGIN, FOOTER_LINE_Y);
                footer.lineTo(PAGE_WIDTH - MARGIN, FOOTER_LINE_Y);
                footer.stroke();

                footer.beginText();
                footer.setFont(regular, 8);
                footer.newLineAtOffset(MARGIN, FOOTER_TEXT_Y);
                footer.showText("SafraLogic · Documento gerado em " + generatedAt);
                footer.endText();

                String pageLabel = "Página " + (index + 1) + " de " + totalPages;
                float labelWidth = regular.getStringWidth(pageLabel) / 1000f * 8f;

                footer.beginText();
                footer.setFont(regular, 8);
                footer.newLineAtOffset(PAGE_WIDTH - MARGIN - labelWidth, FOOTER_TEXT_Y);
                footer.showText(pageLabel);
                footer.endText();
            }
        }
    }

    // -------------------------------------------------------------------------
    // Formatação
    // -------------------------------------------------------------------------

    private String reportTypeLabel(ReportType type) {
        return switch (type) {
            case VISIT -> "Relatório de Visita Técnica";
            case MANAGEMENT -> "Relatório de Manejo";
            case FULL_SEASON -> "Relatório de Safra Completa";
        };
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

    private String periodLabel(ReportRequestDTO request) {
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

    // -------------------------------------------------------------------------
    // Relatório com síntese da IA
    // -------------------------------------------------------------------------

    public byte[] gerarPdfRelatorioAi(ReportRequestDTO request, AiReportResponseDTO aiData, String userId)
            throws IOException {
        Farm farm = farmFacade.findFarmById(request.getFarmId(), userId);
        // O ciclo passa pela posse (SEC-02): nome e cultura de ciclo alheio também são vazamento.
        Cycle cycle = cycleFacade.findById(request.getCycleId(), userId);
        List<Field> fields = request.getFieldIds().stream()
                .map(id -> fieldFacade.findFieldById(id, userId))
                .toList();

        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream baos = new ByteArrayOutputStream()) {

            PDType0Font bold = PDType0Font.load(document, getClass().getResourceAsStream(FONT_BOLD));
            PDType0Font regular = PDType0Font.load(document, getClass().getResourceAsStream(FONT_REGULAR));
            PageWriter pw = new PageWriter(document, bold, regular);

            // Cabeçalho
            pw.writeTitle("Relatório Agronômico", 22);
            pw.writeSpacing(4);
            pw.writeLine("Fazenda: " + farm.getName() + " (" + farm.getCity() + "/" + farm.getState() + ")", 12, bold);
            pw.writeLine("Ciclo/Safra: " + cycle.getName() + " [" + cycle.getCulture() + "]", 12, regular);

            String fieldNames = fields.stream().map(Field::getIdentification).reduce((a, b) -> a + ", " + b).orElse("-");
            pw.writeLine("Talhões: " + fieldNames, 11, regular);

            String geradoEm = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
            pw.writeLine("Gerado em: " + geradoEm, 10, regular);
            pw.writeDivider();

            // Seções da IA
            pw.writeSection("Resumo da Propriedade", aiData.getFarmSummary());
            pw.writeSection("Análise do Ciclo", aiData.getCycleAnalysis());
            pw.writeSection("Destaques das Visitas Técnicas", aiData.getVisitHighlights());

            // Fotos inline após as visitas técnicas
            List<String> imagePaths = aiData.getImagePaths();
            if (imagePaths != null && !imagePaths.isEmpty()) {
                pw.writeSpacing(6);
                for (String objectKey : imagePaths) {
                    try (InputStream imageStream = storageReadPort.getObject(objectKey)) {
                        PDImageXObject image = PDImageXObject.createFromByteArray(
                                document, imageStream.readAllBytes(), objectKey);

                        float maxW = CONTENT_WIDTH;
                        float maxH = 300f;
                        float scale = Math.min(maxW / image.getWidth(), maxH / image.getHeight());
                        pw.writeImage(document, image, image.getWidth() * scale, image.getHeight() * scale);
                        pw.writeSpacing(8);
                    } catch (Exception e) {
                        log.warn("Não foi possível embutir imagem no PDF: objectKey={}, erro={}", objectKey, e.getMessage());
                    }
                }
            }

            pw.writeSection("Insights de Operações", aiData.getOperationInsights());
            pw.writeSection("Recomendações", aiData.getRecommendations());

            pw.finish();
            document.save(baos);
            return baos.toByteArray();
        }
    }

    // =========================================================================
    // Helper de renderização com paginação automática
    // =========================================================================

    private static class PageWriter {

        private final PDDocument document;
        private final PDType0Font bold;
        private final PDType0Font regular;

        private PDPage currentPage;
        private PDPageContentStream stream;
        private float y;

        PageWriter(PDDocument document, PDType0Font bold, PDType0Font regular) throws IOException {
            this.document = document;
            this.bold = bold;
            this.regular = regular;
            newPage();
        }

        // ── Primitivas de página ──────────────────────────────────────────────

        private void newPage() throws IOException {
            if (stream != null) {
                stream.close();
            }
            currentPage = new PDPage(PDRectangle.A4);
            document.addPage(currentPage);
            stream = new PDPageContentStream(document, currentPage);
            y = TOP_Y;
        }

        private void ensureSpace(float needed) throws IOException {
            if (y - needed < BOTTOM_Y) {
                newPage();
            }
        }

        void finish() throws IOException {
            if (stream != null) {
                stream.close();
                stream = null;
            }
        }

        /**
         * Remove o que a fonte não sabe desenhar.
         *
         * {@code showText} estoura com IllegalArgumentException em qualquer
         * caractere sem glifo — não só controle. Foi assim que a síntese da IA
         * derrubou a geração inteira com "No glyph for U+000A" ao devolver um
         * texto com quebra de linha. Vale para o relatório sem IA também: a
         * observação de uma visita digitada com Enter tem o mesmo efeito.
         */
        private String sanitize(String text, PDType0Font font) {
            StringBuilder clean = new StringBuilder(text.length());

            for (int i = 0; i < text.length();) {
                int codePoint = text.codePointAt(i);
                i += Character.charCount(codePoint);

                if (Character.isISOControl(codePoint)) {
                    clean.append(' ');
                    continue;
                }

                String character = new String(Character.toChars(codePoint));
                try {
                    font.getStringWidth(character);
                    clean.append(character);
                } catch (Exception e) {
                    // Sem glifo na fonte (emoji, símbolo raro): melhor perder o
                    // caractere do que perder o documento.
                    clean.append('?');
                }
            }
            return clean.toString();
        }

        private List<String> wrapText(String text, PDType0Font font, float fontSize) throws IOException {
            List<String> lines = new ArrayList<>();
            if (text == null || text.isBlank()) return lines;

            float scale = fontSize / 1000f;

            // Quebra de linha do texto de origem vira quebra de parágrafo aqui.
            // Antes ela seguia embutida numa "palavra" e chegava no showText.
            for (String paragraph : text.split("\\R")) {
                String clean = sanitize(paragraph, font).trim();
                if (clean.isEmpty()) {
                    continue;
                }

                StringBuilder current = new StringBuilder();
                for (String word : clean.split("\\s+")) {
                    String candidate = current.isEmpty() ? word : current + " " + word;
                    float width = font.getStringWidth(candidate) * scale;
                    if (width > CONTENT_WIDTH && !current.isEmpty()) {
                        lines.add(current.toString());
                        current = new StringBuilder(word);
                    } else {
                        current = new StringBuilder(candidate);
                    }
                }
                if (!current.isEmpty()) lines.add(current.toString());
            }
            return lines;
        }

        void writeTitle(String text, float fontSize) throws IOException {
            float lineHeight = fontSize * 1.3f;
            ensureSpace(lineHeight + 4);
            stream.beginText();
            stream.setFont(bold, fontSize);
            stream.newLineAtOffset(MARGIN, y);
            // Sanitiza aqui também: writeTitle escreve direto, sem passar pelo
            // wrapText, então um caractere sem glifo estouraria do mesmo jeito.
            stream.showText(sanitize(text, bold));
            stream.endText();
            y -= lineHeight;
        }

        void writeLine(String text, float fontSize, PDType0Font font) throws IOException {
            List<String> wrapped = wrapText(text, font, fontSize);
            float lineHeight = fontSize * 1.4f;

            for (String line : wrapped) {
                ensureSpace(lineHeight);
                stream.beginText();
                stream.setFont(font, fontSize);
                stream.newLineAtOffset(MARGIN, y);
                stream.showText(line);
                stream.endText();
                y -= lineHeight;
            }
        }

        void writeSpacing(float pts) throws IOException {
            y -= pts;
        }

        void writeDivider() throws IOException {
            float lineY = y - 4;
            ensureSpace(12);
            stream.setLineWidth(0.5f);
            stream.moveTo(MARGIN, lineY);
            stream.lineTo(PAGE_WIDTH - MARGIN, lineY);
            stream.stroke();
            y = lineY - 10;
        }

        void writeSection(String title, String body) throws IOException {
            if (body == null || body.isBlank()) return;

            writeSpacing(8);
            ensureSpace(20);
            writeLine(title, 13, bold);
            writeSpacing(2);
            writeLine(body, 10, regular);
        }

        void writeImage(PDDocument doc, PDImageXObject image, float drawW, float drawH) throws IOException {
            ensureSpace(drawH + 8);
            float x = MARGIN + (CONTENT_WIDTH - drawW) / 2f; // centraliza
            stream.drawImage(image, x, y - drawH, drawW, drawH);
            y -= drawH;
        }
    }
}
