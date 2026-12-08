package com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.model.ToolContext;

import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.field.application.facade.FieldQueryFacade;
import com.safralogic.backend.modules.field.domain.dto.response.FieldResponseDetails;

/**
 * SEC-04: a listagem de talhões usa o usuário do contexto do servidor. A consulta mora fora do {@link FieldTools}
 * porque Fazendas e Talhões a recebem.
 */
@ExtendWith(MockitoExtension.class)
class FieldLookupToolsTest {

    @Mock
    private FieldQueryFacade fieldQueryFacade;
    @Spy
    private ToolCallEventBus toolCallEventBus = new ToolCallEventBus();

    @InjectMocks
    private FieldLookupTools tools;

    @Test
    void listFields_usesTheUserFromTheContext() {
        List<FieldResponseDetails> expected = List.of();
        when(fieldQueryFacade.listFieldDetailsByFarmName("Esperança", "kc-dono")).thenReturn(expected);

        assertThat(tools.listFields("Esperança", null, new ToolContext(ExtractUtils.toolContext("req-1", "kc-dono"))))
                .isSameAs(expected);
    }

    @Test
    void listFields_withoutUserInContext_doesNotCallTheService() {
        ToolContext withoutUser = new ToolContext(Map.of("requestId", "req-1"));

        assertThatThrownBy(() -> tools.listFields("x", null, withoutUser)).isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(fieldQueryFacade);
    }
}
