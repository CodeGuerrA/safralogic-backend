package com.safralogic.backend.modules.ai.application.port;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

import reactor.core.publisher.Flux;

class SpecialistTest {

    private final List<String> received = new ArrayList<>();

    private final Specialist withoutContext = new Specialist() {
        @Override
        public RouteDecision route() {
            return RouteDecision.SIMPLE_AGRO;
        }

        @Override
        public FlowState flow() {
            return FlowState.SIMPLE_AGRO_ACTIVE;
        }

        @Override
        public Flux<String> answer(String message, String userId) {
            received.add(message + "|" + userId);
            return Flux.just("ok");
        }
    };

    @Test
    void answer_specialistThatIgnoresSystemContext_answersTheMessageAsUsual() {
        assertThat(withoutContext.answer("oi", "u1", "contexto").collectList().block()).containsExactly("ok");
        assertThat(received).containsExactly("oi|u1");
    }
}
