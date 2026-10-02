package com.safralogic.backend.modules.ai.infrastructure.tools.registration;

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
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.model.ToolContext;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;
import com.safralogic.backend.modules.farm.application.service.CreateFarmService;
import com.safralogic.backend.modules.farm.application.service.FindFarmsByUserIdService;
import com.safralogic.backend.modules.farm.domain.dto.response.FarmResponseDetails;
import com.safralogic.backend.modules.producer.application.service.SearchProducerService;

/** SEC-04: a listagem de fazendas usa o usuário do contexto do servidor. */
@ExtendWith(MockitoExtension.class)
class FarmToolsTest {

    @Mock
    private CreateFarmService createFarmService;
    @Mock
    private SearchProducerService searchProducerService;
    @Mock
    private ToolCallEventBus toolCallEventBus;
    @Mock
    private FindFarmsByUserIdService findFarmsByUserIdService;

    @InjectMocks
    private FarmTools tools;

    @Test
    void getFarms_usesTheUserFromTheContext() {
        List<FarmResponseDetails> expected = List.of();
        when(findFarmsByUserIdService.execute("kc-dono")).thenReturn(expected);

        List<FarmResponseDetails> result = tools
                .getFarms(new ToolContext(ExtractUtils.toolContext("req-1", "kc-dono")));

        assertThat(result).isSameAs(expected);
        verify(findFarmsByUserIdService).execute("kc-dono");
    }

    @Test
    void getFarms_withoutUserInContext_doesNotCallTheService() {
        ToolContext withoutUser = new ToolContext(Map.of("requestId", "req-1"));

        assertThatThrownBy(() -> tools.getFarms(withoutUser)).isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(findFarmsByUserIdService);
    }
}
