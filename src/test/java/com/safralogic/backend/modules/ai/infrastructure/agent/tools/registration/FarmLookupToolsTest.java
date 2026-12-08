package com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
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
import com.safralogic.backend.modules.farm.application.facade.FarmQueryFacade;
import com.safralogic.backend.modules.farm.domain.dto.response.FarmResponseDetails;

/**
 * SEC-04: a listagem de fazendas usa o usuário do contexto do servidor. A consulta mora fora do {@link FarmTools}
 * porque Fazendas e Talhões a recebem: "minhas fazendas e os meus talhões" se responde sem repasse.
 */
@ExtendWith(MockitoExtension.class)
class FarmLookupToolsTest {

    @Mock
    private FarmQueryFacade farmQueryFacade;
    @Spy
    private ToolCallEventBus toolCallEventBus = new ToolCallEventBus();

    @InjectMocks
    private FarmLookupTools tools;

    @Test
    void getFarms_usesTheUserFromTheContext() {
        List<FarmResponseDetails> expected = List.of();
        when(farmQueryFacade.listFarmDetails("kc-dono")).thenReturn(expected);

        List<FarmResponseDetails> result = tools
                .getFarms(null, new ToolContext(ExtractUtils.toolContext("req-1", "kc-dono")));

        assertThat(result).isSameAs(expected);
        verify(farmQueryFacade).listFarmDetails("kc-dono");
    }

    @Test
    void getFarms_withoutUserInContext_doesNotCallTheService() {
        ToolContext withoutUser = new ToolContext(Map.of("requestId", "req-1"));

        assertThatThrownBy(() -> tools.getFarms(null, withoutUser)).isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(farmQueryFacade);
    }
}
