package com.safralogic.backend.modules.ai.api.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import org.springframework.context.annotation.Import;

import com.safralogic.backend.modules.ai.api.dto.request.ChatRequest;

import tools.jackson.databind.json.JsonMapper;

/**
 * O JsonMapper do Boot (o que lê o corpo HTTP) sai com o teto de string no tamanho do anexo, e não com o padrão
 * de 100.000.000 do Boot 4.1: uma string maior é recusada pelo parser, antes de ir inteira para a memória.
 */
@JsonTest(properties = "spring.autoconfigure.exclude="
        // O spring-boot-starter-classic (ponte da migração) traz os módulos Gson e Jsonb sem as bibliotecas.
        + "org.springframework.boot.gson.autoconfigure.GsonTesterTestAutoConfiguration,"
        + "org.springframework.boot.jsonb.autoconfigure.JsonbTesterTestAutoConfiguration")
@Import(ChatJacksonConfig.class)
class ChatJacksonConfigTest {

    @Autowired
    private JsonMapper mapper;

    @Test
    void theHttpMapperCapsStringsAtTheAttachmentLimit() {
        assertThat(mapper.tokenStreamFactory().streamReadConstraints().getMaxStringLength())
                .isEqualTo(ChatRequest.MAX_BASE64_CHARS);
    }
}
