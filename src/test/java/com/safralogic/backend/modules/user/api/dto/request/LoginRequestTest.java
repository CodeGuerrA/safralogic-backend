package com.safralogic.backend.modules.user.api.dto.request;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class LoginRequestTest {

    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    @Test
    void should_DeserializeWithoutOfflineAccess_when_FieldIsAbsent() throws Exception {
        LoginRequest request = objectMapper.readValue(
                "{\"username\":\"user\",\"password\":\"pass\"}", LoginRequest.class);

        assertThat(request.username()).isEqualTo("user");
        assertThat(request.offlineAccess()).isNull();
    }

    @Test
    void should_DeserializeOfflineAccess_when_FieldIsPresent() throws Exception {
        LoginRequest request = objectMapper.readValue(
                "{\"username\":\"user\",\"password\":\"pass\",\"offlineAccess\":true}", LoginRequest.class);

        assertThat(request.offlineAccess()).isTrue();
    }
}
