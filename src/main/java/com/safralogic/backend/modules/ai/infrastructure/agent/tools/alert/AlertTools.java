package com.safralogic.backend.modules.ai.infrastructure.agent.tools.alert;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.alert.application.facade.AlertReader;
import com.safralogic.backend.modules.alert.domain.entity.Alert;
import com.safralogic.backend.modules.alert.domain.enums.AlertSeverity;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.AlertToolResult;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.UnreadAlertsToolResult;

import lombok.RequiredArgsConstructor;

/**
 * Alertas do usuário pelo chat (operação atrasada, risco climático, laudo vencido, plantio fora da janela). Só
 * leitura: o dono vem do contexto do servidor, a lista sai sem identificador e a gravidade é a de hoje.
 */
@Component
@RequiredArgsConstructor
public class AlertTools {

    /** A primeira página do sino: os não lidos primeiro, depois os mais recentes. */
    private static final Pageable FIRST_PAGE = PageRequest.of(0, 20);

    private final ToolCallEventBus toolCallEventBus;
    private final AlertReader alerts;
    private final Clock clock;

    @Tool(description = """
            Lists the user's alerts (avisos): overdue operations, weather risks for scheduled operations, expired soil
            reports and plantings outside the ZARC window. Unread ones come first, then the most recent (up to 20).
            Use when the user asks what needs attention or what is late: "tenho algum alerta?", "o que está atrasado?",
            "quais avisos eu tenho?". By default only open alerts; pass includeResolved=true only when the user asks for the history.
            Present as a short list with urgency, farm, field and what happened. Never show internal IDs.
            """)
    public List<AlertToolResult> listAlerts(
            @ToolParam(required = false, description = "true to include alerts already resolved (history). Omit for open alerts only.") Boolean includeResolved,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);
        LocalDate today = LocalDate.now(clock);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.LIST_ALERTS,
                () -> alerts.list(userId, Boolean.TRUE.equals(includeResolved), FIRST_PAGE).stream()
                        .map(alert -> toResult(alert, today)).toList());
    }

    @Tool(description = """
            Counts the user's open alerts that were not read yet (the number on the bell).
            Use when the user asks only how many: "quantos alertas eu tenho?", "tenho aviso novo?".
            """)
    public UnreadAlertsToolResult countUnreadAlerts(ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.COUNT_UNREAD_ALERTS,
                () -> new UnreadAlertsToolResult(alerts.countUnread(userId)));
    }

    private static AlertToolResult toResult(Alert alert, LocalDate today) {
        return new AlertToolResult(alert.getType().getDescription(), urgency(alert.severityAt(today)),
                alert.getMessage(), alert.getFarmName(), alert.getFieldName(), alert.getReferenceDate(),
                alert.daysLateAt(today), alert.getReadAt() != null);
    }

    /** Em texto, como a tela: urgência nunca só por cor. */
    private static String urgency(AlertSeverity severity) {
        return severity == AlertSeverity.HIGH ? "Urgente" : "Atenção";
    }
}
