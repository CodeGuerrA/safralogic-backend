package com.safralogic.backend.modules.reports.infrastructure.email;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.reports.domain.dto.RenderedReportEmail;
import com.safralogic.backend.modules.reports.domain.dto.ReportEmailContent;
import com.safralogic.backend.modules.reports.domain.dto.ReportHighlight;
import com.safralogic.backend.modules.reports.domain.port.ReportEmailPort;
import com.safralogic.backend.shared.infrastructure.email.service.SmtpAttachmentMailAdapter;
import com.safralogic.backend.shared.infrastructure.email.template.EmailTemplateProcessor;

import lombok.RequiredArgsConstructor;

/**
 * Monta o e-mail do relatório (HTML por Thymeleaf, onde {@code th:text} escapa todo texto de quem escreve, e a
 * versão em texto puro) e entrega ao envio SMTP compartilhado do núcleo comum (sem nova tentativa), como o módulo de usuário faz com o mesmo processador de template. A mensagem do técnico é texto puro:
 * cada parágrafo (linha em branco) vira um {@code <p>}, nunca HTML vindo do cliente.
 */
@Component
@RequiredArgsConstructor
public class ReportEmailAdapter implements ReportEmailPort {

    private static final String TEMPLATE = "report-delivery";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.of("pt", "BR"));
    private static final int PREHEADER_MAX = 110;

    private final EmailTemplateProcessor templateProcessor;
    private final SmtpAttachmentMailAdapter mailSender;

    @Override
    public RenderedReportEmail render(ReportEmailContent content) {
        String date = content.reportDate().format(DATE);
        List<List<String>> paragraphs = paragraphsOf(content.message());

        Map<String, Object> variables = new HashMap<>();
        variables.put("subject", content.subject());
        variables.put("preheader", preheader(content));
        variables.put("recipientName", content.recipientName());
        variables.put("paragraphs", paragraphs);
        variables.put("reportType", content.reportTypeLabel());
        variables.put("fieldName", content.fieldName());
        variables.put("farmName", content.farmName());
        variables.put("reportDate", date);
        variables.put("attachmentFileName", content.attachmentFileName());
        variables.put("attachmentSize", sizeLabel(content.attachmentSizeBytes()));
        variables.put("highlights", content.highlights());
        variables.put("senderName", content.senderName());
        variables.put("senderEmail", blankToNull(content.senderEmail()));

        return new RenderedReportEmail(content.subject(), templateProcessor.process(TEMPLATE, variables),
                plainText(content, paragraphs, date));
    }

    @Override
    public void send(ReportEmailContent content, byte[] pdf) {
        RenderedReportEmail email = render(content);
        mailSender.send(content.recipientEmail(), blankToNull(content.senderEmail()),
                content.senderName(), email.subject(), email.html(), email.text(), content.attachmentFileName(), pdf);
    }

    static List<List<String>> paragraphsOf(String message) {
        List<List<String>> paragraphs = new ArrayList<>();
        if (message == null) {
            return paragraphs;
        }
        for (String block : message.replace("\r\n", "\n").replace('\r', '\n').split("\n[ \t]*\n+")) {
            String trimmed = block.strip();
            if (!trimmed.isEmpty()) {
                paragraphs.add(List.of(trimmed.split("\n")).stream().map(String::strip).toList());
            }
        }
        return paragraphs;
    }

    private static String preheader(ReportEmailContent content) {
        String flat = content.message() == null ? "" : content.message().replaceAll("\\s+", " ").strip();
        String base = flat.isEmpty() ? content.reportTypeLabel() + (content.fieldName() == null ? "" : " - " + content.fieldName()) : flat;
        return base.length() <= PREHEADER_MAX ? base : base.substring(0, PREHEADER_MAX - 1).stripTrailing() + "…";
    }

    private static String plainText(ReportEmailContent content, List<List<String>> paragraphs, String date) {
        StringBuilder text = new StringBuilder();
        text.append("Olá, ").append(content.recipientName()).append(".\n\n");
        for (List<String> paragraph : paragraphs) {
            text.append(String.join("\n", paragraph)).append("\n\n");
        }
        text.append("Dados do relatório\n")
                .append("Tipo: ").append(content.reportTypeLabel()).append('\n');
        if (content.fieldName() != null) {
            text.append("Talhão: ").append(content.fieldName()).append('\n');
        }
        text.append("Fazenda: ").append(content.farmName()).append('\n')
                .append("Data: ").append(date).append('\n');
        for (ReportHighlight highlight : content.highlights()) {
            text.append(highlight.label()).append(": ").append(highlight.value()).append('\n');
        }
        text.append('\n')
                .append("O relatório completo segue em anexo (PDF, ").append(sizeLabel(content.attachmentSizeBytes()))
                .append("): ").append(content.attachmentFileName()).append(".\n\n")
                .append("Atenciosamente,\n").append(content.senderName()).append('\n');
        if (blankToNull(content.senderEmail()) != null) {
            text.append(content.senderEmail()).append('\n');
        }
        text.append("\n--\nEnviado pelo SafraLogic.");
        return text.toString();
    }

    /** "240 KB", "1,2 MB": o tamanho que o produtor vai encontrar no anexo. */
    static String sizeLabel(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return Math.round(bytes / 1024.0) + " KB";
        }
        return String.format(Locale.of("pt", "BR"), "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
