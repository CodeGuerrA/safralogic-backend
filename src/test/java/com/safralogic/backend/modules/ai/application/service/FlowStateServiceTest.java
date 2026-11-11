package com.safralogic.backend.modules.ai.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;

/** O fluxo ativo é por usuário: o roteador usa isso para puxar mensagens curtas para o assunto em andamento. */
class FlowStateServiceTest {

    private final FlowStateService service = new FlowStateService();

    @Test
    void userWithoutAFlow_isOnNone() {
        assertThat(service.getFlow("kc-a")).isEqualTo(FlowState.NONE);
    }

    @Test
    void setFlow_isKeptPerUser() {
        service.setFlow("kc-a", FlowState.FARM_ACTIVE);
        service.setFlow("kc-b", FlowState.FIELD_ACTIVE);

        assertThat(service.getFlow("kc-a")).isEqualTo(FlowState.FARM_ACTIVE);
        assertThat(service.getFlow("kc-b")).isEqualTo(FlowState.FIELD_ACTIVE);
    }

    @Test
    void setFlow_toNone_clearsTheFlow() {
        service.setFlow("kc-a", FlowState.FARM_ACTIVE);

        service.setFlow("kc-a", FlowState.NONE);

        assertThat(service.getFlow("kc-a")).isEqualTo(FlowState.NONE);
    }

    @Test
    void clearFlow_clearsOnlyThatUser() {
        service.setFlow("kc-a", FlowState.FARM_ACTIVE);
        service.setFlow("kc-b", FlowState.FARM_ACTIVE);

        service.clearFlow("kc-a");

        assertThat(service.getFlow("kc-a")).isEqualTo(FlowState.NONE);
        assertThat(service.getFlow("kc-b")).isEqualTo(FlowState.FARM_ACTIVE);
    }

    @Test
    void setFlow_replacesThePreviousFlow() {
        service.setFlow("kc-a", FlowState.FARM_ACTIVE);
        service.setFlow("kc-a", FlowState.OPERATION_ACTIVE);

        assertThat(service.getFlow("kc-a")).isEqualTo(FlowState.OPERATION_ACTIVE);
    }
}
