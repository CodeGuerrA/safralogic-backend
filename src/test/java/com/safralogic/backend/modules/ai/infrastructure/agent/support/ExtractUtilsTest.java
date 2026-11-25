package com.safralogic.backend.modules.ai.infrastructure.agent.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

/**
 * SEC-04: o dono dos dados numa chamada de ferramenta vem do servidor (o JWT da
 * requisição, posto no ToolContext pelo worker), nunca de um parâmetro que o
 * modelo preenche. Sem usuário no contexto, a ferramenta não roda.
 */
class ExtractUtilsTest {

    @Test
    void userId_comesFromTheServerContext() {
        ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", "kc-dono"));

        assertThat(ExtractUtils.requireUserId(context)).isEqualTo("kc-dono");
        assertThat(ExtractUtils.extractRequestId(context)).isEqualTo("req-1");
    }

    @Test
    void missingUser_isRefusedInsteadOfGuessed() {
        assertThatThrownBy(() -> ExtractUtils.requireUserId(new ToolContext(Map.of("requestId", "req-1"))))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> ExtractUtils.requireUserId(null)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void conversationId_isTheUsersByDefault_andTheContextsWhenPresent() {
        ToolContext shared = new ToolContext(ExtractUtils.toolContext("req-1", "kc-dono"));
        ToolContext own = new ToolContext(Map.of("requestId", "req-1", "userId", "kc-dono",
                "conversationId", "OPERATION_kc-dono"));

        assertThat(ExtractUtils.conversationId(shared, "kc-dono")).isEqualTo("kc-dono");
        assertThat(ExtractUtils.conversationId(own, "kc-dono")).isEqualTo("OPERATION_kc-dono");
        assertThat(ExtractUtils.conversationId(new ToolContext(Map.of("requestId", "req-1")), "kc-dono"))
                .isEqualTo("kc-dono");
    }

    @Test
    void contextWithoutUser_cannotBeBuilt() {
        assertThatThrownBy(() -> ExtractUtils.toolContext("req-1", " "))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
