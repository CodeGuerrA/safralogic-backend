package com.safralogic.backend.modules.ai.infrastructure.agent.tools.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.AlertToolResult;
import com.safralogic.backend.modules.alert.application.facade.AlertReader;
import com.safralogic.backend.modules.alert.domain.entity.Alert;
import com.safralogic.backend.modules.alert.domain.enums.AlertSeverity;
import com.safralogic.backend.modules.alert.domain.enums.AlertType;

/** Alertas pelo chat: só leitura, sempre do usuário do contexto, sem identificador para o modelo. */
class AlertToolsTest {

    private static final String USER = "kc-dono";
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 26);

    private final AlertReader alerts = mock(AlertReader.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-26T15:00:00Z"), ZoneOffset.UTC);
    private final AlertTools tools = new AlertTools(new ToolCallEventBus(), alerts, clock);
    private final ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", USER));

    private static Alert overdue(LocalDate date) {
        return Alert.builder().id(99L).userId(USER).type(AlertType.OVERDUE_OPERATION).severity(AlertSeverity.MEDIUM)
                .message("A operação de plantio no talhão T1 estava marcada e ainda não foi finalizada.")
                .farmName("Boa Vista").fieldName("T1").operationId(5L).referenceDate(date).build();
    }

    @Test
    void listAlerts_asksTheFirstPageOfTheContextUser_andNeverExposesIds() throws Exception {
        when(alerts.list(eq(USER), eq(false), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(overdue(TODAY.minusDays(8)))));

        List<AlertToolResult> result = tools.listAlerts(null, context);

        ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
        verify(alerts).list(eq(USER), eq(false), page.capture());
        assertThat(page.getValue().getPageNumber()).isZero();
        assertThat(page.getValue().getPageSize()).isEqualTo(20);
        assertThat(result).singleElement().satisfies(alert -> {
            assertThat(alert.type()).isEqualTo("Operação atrasada");
            assertThat(alert.urgency()).isEqualTo("Urgente");
            assertThat(alert.daysLate()).isEqualTo(8);
            assertThat(alert.fieldName()).isEqualTo("T1");
            assertThat(alert.read()).isFalse();
        });
        String json = new ObjectMapper().findAndRegisterModules().writeValueAsString(result);
        assertThat(json).doesNotContain("\"id\"").doesNotContain("99").doesNotContain("operationId");
    }

    @Test
    void listAlerts_includeResolved_isPassedOn() {
        when(alerts.list(eq(USER), eq(true), any(Pageable.class))).thenReturn(Page.empty());

        assertThat(tools.listAlerts(true, context)).isEmpty();

        verify(alerts).list(eq(USER), eq(true), any(Pageable.class));
    }

    @Test
    void listAlerts_severityFollowsTheDaysLateOfToday_notTheStoredOne() {
        when(alerts.list(eq(USER), eq(false), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(overdue(TODAY.minusDays(2)))));

        assertThat(tools.listAlerts(false, context)).singleElement()
                .extracting(AlertToolResult::urgency).isEqualTo("Atenção");
    }

    @Test
    void countUnreadAlerts_usesTheContextUser() {
        when(alerts.countUnread(USER)).thenReturn(3L);

        assertThat(tools.countUnreadAlerts(context).unread()).isEqualTo(3L);
    }

    @Test
    void withoutUserInTheContext_nothingIsRead() {
        ToolContext withoutUser = new ToolContext(Map.of("requestId", "req-1"));

        assertThatThrownBy(() -> tools.listAlerts(null, withoutUser)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> tools.countUnreadAlerts(withoutUser)).isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(alerts);
    }

    @Test
    void anotherUsersAlerts_neverComeBack_becauseTheFacadeIsAskedOnlyForTheContextUser() {
        when(alerts.list(eq("kc-outro"), eq(false), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(overdue(TODAY))));
        when(alerts.list(eq(USER), eq(false), any(Pageable.class))).thenReturn(Page.empty());

        assertThat(tools.listAlerts(false, context)).isEmpty();
    }
}
