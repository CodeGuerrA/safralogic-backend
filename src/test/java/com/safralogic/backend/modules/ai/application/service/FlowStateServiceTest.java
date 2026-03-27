package com.safralogic.backend.modules.ai.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.application.worker.FlowState;

class FlowStateServiceTest {

    private FlowStateService flowStateService;

    @BeforeEach
    void setUp() {
        flowStateService = new FlowStateService();
    }

    @Test
    @DisplayName("Deve retornar NONE para userId sem fluxo ativo")
    void should_return_none_for_new_user() {
        assertThat(flowStateService.getFlow("user-novo")).isEqualTo(FlowState.NONE);
    }

    @Test
    @DisplayName("Deve retornar REGISTRATION_ACTIVE após setFlow")
    void should_return_registration_active_after_set() {
        flowStateService.setFlow("user-1", FlowState.REGISTRATION_ACTIVE);

        assertThat(flowStateService.getFlow("user-1")).isEqualTo(FlowState.REGISTRATION_ACTIVE);
    }

    @Test
    @DisplayName("Deve retornar NONE após clearFlow")
    void should_return_none_after_clear() {
        flowStateService.setFlow("user-1", FlowState.REGISTRATION_ACTIVE);
        flowStateService.clearFlow("user-1");

        assertThat(flowStateService.getFlow("user-1")).isEqualTo(FlowState.NONE);
    }

    @Test
    @DisplayName("Deve isolar estado por userId")
    void should_isolate_state_per_user() {
        flowStateService.setFlow("user-1", FlowState.REGISTRATION_ACTIVE);

        assertThat(flowStateService.getFlow("user-2")).isEqualTo(FlowState.NONE);
    }

    @Test
    @DisplayName("Deve remover fluxo ao setar NONE")
    void should_remove_flow_when_set_to_none() {
        flowStateService.setFlow("user-1", FlowState.REGISTRATION_ACTIVE);
        flowStateService.setFlow("user-1", FlowState.NONE);

        assertThat(flowStateService.getFlow("user-1")).isEqualTo(FlowState.NONE);
    }
}
