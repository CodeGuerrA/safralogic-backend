package com.safralogic.backend.modules.reports.application.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.domain.dto.ReportHighlight;
import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.visit.domain.entity.Visit;

import lombok.RequiredArgsConstructor;

/**
 * Os 3 a 5 números que o e-mail destaca do relatório, por tipo. Lê pelo mesmo {@link ReportDataLoader} que
 * monta o PDF, com o mesmo recorte (talhão, safra e período do relatório), então o e-mail e o PDF anexado
 * contam a mesma história.
 */
@Service
@RequiredArgsConstructor
public class ReportEmailSummaryService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.of("pt", "BR"));

    private final ReportDataLoader dataLoader;

    public List<ReportHighlight> highlights(Report report, String userId) {
        ReportData data = dataLoader.load(GenerateReportDomainRequest.builder()
                .farmId(report.getFarmId())
                .fieldIds(report.getFieldId() == null ? List.of() : List.of(report.getFieldId()))
                .cycleId(report.getCycleId())
                .type(report.getType())
                .periodStart(report.getPeriodStart())
                .periodEnd(report.getPeriodEnd())
                .build(), userId);

        return switch (report.getType()) {
            case VISIT -> visitHighlights(data.visits());
            case MANAGEMENT -> managementHighlights(data.operations());
            case FULL_SEASON -> seasonHighlights(data);
        };
    }

    private List<ReportHighlight> visitHighlights(List<Visit> visits) {
        List<ReportHighlight> items = new ArrayList<>();
        items.add(new ReportHighlight("Visitas no período", String.valueOf(visits.size())));
        // A lista vem do mais recente ao mais antigo.
        visits.stream().findFirst().ifPresent(last -> items.add(new ReportHighlight("Última visita",
                formatDate(last.getDate()) + (blank(last.getTitle()) ? "" : ", " + last.getTitle()))));
        int diagnosticItems = visits.stream().mapToInt(v -> v.getDiagnosticItems().size()).sum();
        if (diagnosticItems > 0) {
            items.add(new ReportHighlight("Itens de diagnóstico", String.valueOf(diagnosticItems)));
        }
        int photos = visits.stream().mapToInt(v -> v.getPhotos() == null ? 0 : v.getPhotos().size()).sum();
        if (photos > 0) {
            items.add(new ReportHighlight("Fotos registradas", String.valueOf(photos)));
        }
        return items;
    }

    private List<ReportHighlight> managementHighlights(List<Operation> operations) {
        List<ReportHighlight> items = new ArrayList<>();
        items.add(new ReportHighlight("Operações no período", String.valueOf(operations.size())));
        operations.stream().findFirst().ifPresent(last -> items.add(new ReportHighlight("Última operação",
                last.getType().getDescription() + ", " + formatDate(last.getDate()))));
        BigDecimal area = operations.stream().map(Operation::getArea).filter(a -> a != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (area.signum() > 0) {
            items.add(new ReportHighlight("Área trabalhada", formatHectares(area)));
        }
        return items;
    }

    private List<ReportHighlight> seasonHighlights(ReportData data) {
        List<ReportHighlight> items = new ArrayList<>();
        Cycle cycle = data.cycle();
        if (cycle != null) {
            items.add(new ReportHighlight("Safra", cycle.getName()
                    + (blank(cycle.getCulture()) ? "" : ", " + cycle.getCulture())));
            items.add(new ReportHighlight("Período da safra", formatDate(cycle.getStartDate()) + " a "
                    + (cycle.getEndDate() == null ? "em andamento" : formatDate(cycle.getEndDate()))));
        }
        items.add(new ReportHighlight("Visitas", String.valueOf(data.visits().size())));
        items.add(new ReportHighlight("Operações", String.valueOf(data.operations().size())));
        data.fields().stream().map(Field::getArea).filter(a -> a != null).reduce(BigDecimal::add)
                .ifPresent(area -> items.add(new ReportHighlight("Área do talhão", formatHectares(area))));
        return items;
    }

    private static String formatHectares(BigDecimal area) {
        return String.format(Locale.of("pt", "BR"), "%,.1f ha", area.setScale(1, RoundingMode.HALF_UP));
    }

    private static String formatDate(LocalDate date) {
        return date == null ? "—" : date.format(DATE);
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
