package com.safralogic.backend.modules.reports.application.service;

import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocument;
import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocument.DocumentStep;
import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocument.DocumentValue;

/**
 * CSV do histórico de cálculos do talhão (CALC-11), uma linha por valor: todos os métodos
 * cabem nas mesmas colunas e a tabela dinâmica do Excel faz o resto.
 *
 * Para o Excel em pt-BR abrir sem configurar nada: separador ";", números já com vírgula
 * decimal e UTF-8 com BOM (sem ele, o Excel lê os acentos como Latin-1). Aspas e CRLF pela
 * RFC 4180. Célula de texto que começa com =, +, - ou @ ganha um apóstrofo na frente
 * (OWASP, CSV Injection): o nome do arquivo e o laboratório lido pela IA vêm de fora.
 */
@Component
public class SoilCalculationCsv {

    private static final String BOM = "﻿";
    private static final String SEPARATOR = ";";
    private static final String LINE_END = "\r\n";
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final Pattern PT_BR_NUMBER = Pattern.compile("-?\\d{1,3}(\\.\\d{3})*(,\\d+)?|-?\\d+(,\\d+)?");
    private static final List<String> HEADER = List.of("Data", "Cálculo", "Método", "Tipo", "Campo", "Valor",
            "Unidade");

    public byte[] write(List<SoilCalculationDocument> documents) {
        StringBuilder csv = new StringBuilder(BOM);
        line(csv, HEADER);
        for (SoilCalculationDocument document : documents) {
            String date = document.createdAt() == null ? "" : DATE_TIME.format(document.createdAt());
            List<String> key = List.of(date, String.valueOf(document.id()), document.methodName());
            row(csv, key, "origem", "Laudo de origem", document.reportOriginText(), null);
            for (DocumentValue value : document.inputs()) {
                row(csv, key, "entrada", value.label(), value.value(), value.unit());
            }
            for (DocumentValue value : document.results()) {
                row(csv, key, "resultado", value.label(), value.value(), value.unit());
            }
            for (DocumentStep step : document.steps()) {
                // Passo de decisão (indicação do gesso) não tem número: o motivo sai nas observações.
                if (step.result() != null) {
                    row(csv, key, "passo da fita", step.label(), step.result(), step.unit());
                }
            }
            for (String note : document.notes()) {
                row(csv, key, "observação", "Observação", note, null);
            }
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void row(StringBuilder csv, List<String> key, String type, String field, String value,
            String unit) {
        line(csv, List.of(key.get(0), key.get(1), key.get(2), type, field, value, unit == null ? "" : unit));
    }

    private static void line(StringBuilder csv, List<String> cells) {
        csv.append(String.join(SEPARATOR, cells.stream().map(SoilCalculationCsv::cell).toList())).append(LINE_END);
    }

    /** Célula entre aspas (RFC 4180), com o apóstrofo contra fórmula; número pt-BR passa intacto. */
    static String cell(String value) {
        String text = value == null ? "" : value;
        if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0 && !PT_BR_NUMBER.matcher(text).matches()) {
            text = "'" + text;
        }
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }
}
