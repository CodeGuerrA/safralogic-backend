package com.safralogic.backend.modules.ai.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;

class ChatRetentionTest {

    @Test
    void idle_default_isThirtyMinutes() {
        assertThat(ChatRetention.IDLE).isEqualTo(Duration.ofMinutes(30));
    }
}
