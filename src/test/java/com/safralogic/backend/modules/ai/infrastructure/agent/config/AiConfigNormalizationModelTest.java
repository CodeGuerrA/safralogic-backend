package com.safralogic.backend.modules.ai.infrastructure.agent.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.CapturingChatModel;

class AiConfigNormalizationModelTest {

  private static final String HAIKU_4_5 = "claude-haiku-4-5-20251001";

  @Test
  void normalizationAgentSendsTheConfiguredModelToTheProvider() {
    var model = new CapturingChatModel("ok");
    ChatClient agent = new AiConfig().normalizationAgent(ChatClient.builder(model), HAIKU_4_5);

    agent.prompt().user("x").call().content();

    assertThat(model.prompts().get(0).getOptions().getModel()).isEqualTo(HAIKU_4_5);
  }

  @Test
  void applicationPropertiesPointTheFormatterToHaiku45AndNoRetiredModelRemains() throws Exception {
    Properties props = new Properties();
    // O src/test/resources tem o próprio application.properties; aqui vale o de produção.
    try (InputStream in = Files.newInputStream(Path.of("src/main/resources/application.properties"))) {
      props.load(in);
    }

    assertThat(props.getProperty("safralogic.ai.normalization-model")).isEqualTo(HAIKU_4_5);
    assertThat(props.getProperty("spring.ai.anthropic.chat.options.model")).isEqualTo(HAIKU_4_5);
  }
}
