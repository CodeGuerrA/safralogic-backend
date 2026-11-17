package com.safralogic.backend.modules.alert.domain.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

import com.safralogic.backend.modules.alert.domain.enums.AlertSeverity;
import com.safralogic.backend.modules.alert.domain.enums.AlertType;
import com.safralogic.backend.modules.alert.domain.model.OperationRef;
import com.safralogic.backend.modules.alert.domain.model.SoilReportRef;
import com.safralogic.backend.modules.alert.domain.model.WeatherFinding;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Um aviso para uma pessoa. Nasce de uma rotina do sistema, é lido pela pessoa e some da lista de abertos
 * quando a causa deixa de existir ({@link #resolve}).
 *
 * A chave de desduplicação ({@code dedupeKey}) é a identidade do fato: a mesma operação atrasada, o mesmo
 * risco para a mesma data, o mesmo laudo vencido geram a mesma chave, e a rotina pode rodar de novo sem
 * repetir o aviso. Os nomes de talhão e fazenda são o retrato do dia em que o aviso nasceu.
 */
@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class Alert {

    private static final DateTimeFormatter BR_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("pt-BR"));

    private Long id;
    private String userId;
    private AlertType type;
    private AlertSeverity severity;
    private String message;
    private Long farmId;
    private String farmName;
    private Long fieldId;
    private String fieldName;
    /** Nulo no alerta de laudo, que não nasce de uma operação. */
    private Long operationId;
    /** O dia a que o fato se refere: data da operação ou data do laudo. */
    private LocalDate referenceDate;
    private String dedupeKey;
    private LocalDateTime readAt;
    private LocalDateTime resolvedAt;
    private LocalDateTime createdAt;

    /** Dias de atraso a partir do dia de hoje; os dias NÃO ficam na mensagem, que é do dia da criação. */
    private static final int DAYS_LATE_FOR_HIGH = 7;

    public static Alert overdueOperation(OperationRef op, LocalDate today) {
        String message = "A operação de %s no talhão %s estava marcada para %s e ainda não foi finalizada."
                .formatted(op.typeLabel().toLowerCase(Locale.forLanguageTag("pt-BR")), op.fieldName(),
                        op.date().format(BR_DATE));
        Alert alert = fromOperation(op, AlertType.OVERDUE_OPERATION, AlertSeverity.MEDIUM, message,
                // A data entra na chave: reagendada e atrasada de novo é outro fato, e avisa de novo.
                "OVERDUE_OPERATION:" + op.operationId() + ":" + op.date());
        return alert.toBuilder().severity(alert.severityAt(today)).build();
    }

    /** Dias de atraso em {@code today}, só para operação atrasada; nulo nos outros tipos. */
    public Integer daysLateAt(LocalDate today) {
        if (type != AlertType.OVERDUE_OPERATION || referenceDate == null) {
            return null;
        }
        return (int) Math.max(0, ChronoUnit.DAYS.between(referenceDate, today));
    }

    /**
     * A gravidade em {@code today}: o atraso agrava com os dias, então é calculada na leitura e não fica
     * congelada no valor do dia em que o alerta nasceu. Nos outros tipos vale a gravidade gravada.
     */
    public AlertSeverity severityAt(LocalDate today) {
        Integer late = daysLateAt(today);
        if (late == null) {
            return severity;
        }
        return late >= DAYS_LATE_FOR_HIGH ? AlertSeverity.HIGH : AlertSeverity.MEDIUM;
    }

    public static Alert weatherRisk(OperationRef op, WeatherFinding finding) {
        String message = "%s em %s no talhão %s: %s".formatted(
                op.typeLabel(), op.date().format(BR_DATE), op.fieldName(), finding.message());
        // A data entra na chave: operação reagendada para outro dia é outro fato, com outra previsão.
        return fromOperation(op, AlertType.WEATHER_RISK, finding.severity(), message,
                "WEATHER_RISK:" + op.operationId() + ":" + op.date());
    }

    /** Plantio pendente com a data fora da janela do ZARC: atenção, não urgência (o técnico pode manter a data). */
    public static Alert zarcPlantingOutOfWindow(OperationRef op) {
        String message = "O plantio de %s no talhão %s está fora da janela do ZARC. Confira a data ou o grupo da cultivar."
                .formatted(op.date().format(BR_DATE), op.fieldName());
        // A data entra na chave: plantio remarcado para outra data fora da janela é outro fato, e avisa de novo.
        return fromOperation(op, AlertType.ZARC_PLANTING_OUT_OF_WINDOW, AlertSeverity.MEDIUM, message,
                "ZARC_PLANTING_OUT_OF_WINDOW:" + op.operationId() + ":" + op.date());
    }

    public static Alert soilReportExpired(SoilReportRef report, int maxAgeMonths) {
        String message = "O laudo de solo mais recente do talhão %s foi enviado em %s, há mais de %d meses. Programe uma nova coleta."
                .formatted(report.fieldName(), report.reportDate().format(BR_DATE), maxAgeMonths);
        // A data do laudo entra na chave: laudo novo e depois vencido de novo é outro fato.
        return Alert.builder()
                .userId(report.userId())
                .type(AlertType.SOIL_REPORT_EXPIRED)
                .severity(AlertSeverity.MEDIUM)
                .message(message)
                .farmId(report.farmId())
                .farmName(report.farmName())
                .fieldId(report.fieldId())
                .fieldName(report.fieldName())
                .referenceDate(report.reportDate())
                .dedupeKey("SOIL_REPORT_EXPIRED:" + report.fieldId() + ":" + report.reportDate())
                .build();
    }

    private static Alert fromOperation(OperationRef op, AlertType type, AlertSeverity severity, String message,
            String dedupeKey) {
        return Alert.builder()
                .userId(op.userId())
                .type(type)
                .severity(severity)
                .message(message)
                .farmId(op.farmId())
                .farmName(op.farmName())
                .fieldId(op.fieldId())
                .fieldName(op.fieldName())
                .operationId(op.operationId())
                .referenceDate(op.date())
                .dedupeKey(dedupeKey)
                .build();
    }

    public boolean isOpen() {
        return resolvedAt == null;
    }

    public boolean isUnread() {
        return readAt == null;
    }

    /** Idempotente: ler de novo não muda a hora da primeira leitura. */
    public void markRead(LocalDateTime now) {
        if (readAt == null) {
            readAt = now;
        }
    }

    /** Idempotente: a causa já foi resolvida, a hora da primeira resolução fica. */
    public void resolve(LocalDateTime now) {
        if (resolvedAt == null) {
            resolvedAt = now;
        }
    }
}
