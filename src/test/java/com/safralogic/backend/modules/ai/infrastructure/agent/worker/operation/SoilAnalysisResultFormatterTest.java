package com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;

import com.safralogic.backend.modules.ai.application.exception.AiIntegrationException;

import reactor.core.publisher.Flux;

class SoilAnalysisResultFormatterTest {

  private static SoilAnalysisResultFormatter formatterOver(CapturingChatModel model) {
    return new SoilAnalysisResultFormatter(ChatClient.create(model));
  }

  @Test
  void appendsTheFixedConsultationNoticeAfterTheFormattedTable() {
    var formatter = formatterOver(new CapturingChatModel("## Lab X | 01/01/2026 | 1 amostras\n", "| Ca | 3,2 |"));

    String result = String.join("", formatter.normalizeStream("{\"campos\":{}}").collectList().block());

    assertThat(result).startsWith("## Lab X | 01/01/2026 | 1 amostras\n| Ca | 3,2 |");
    assertThat(result).endsWith(SoilAnalysisResultFormatter.CONSULTATION_NOTICE);
    assertThat(SoilAnalysisResultFormatter.CONSULTATION_NOTICE)
        .contains("não passaram pela conferência com os índices do laboratório")
        .contains("envie o laudo pelo talhão");
  }

  @Test
  void noticeIsWrittenByTheCodeAndNeverRequestedFromTheModel() {
    var model = new CapturingChatModel("| Ca | 3,2 |");
    formatterOver(model).normalizeStream("{\"campos\":{}}").collectList().block();

    String systemPrompt = model.prompts().get(0).getSystemMessage().getText();
    assertThat(systemPrompt).doesNotContain("Leitura para consulta");
  }

  @Test
  void blankInputFailsWithoutAnyNotice() {
    var formatter = formatterOver(new CapturingChatModel("x"));

    assertThatThrownBy(() -> formatter.normalizeStream(" ").collectList().block())
        .isInstanceOf(AiIntegrationException.class);
  }

  @Test
  void modelFailureStaysAnErrorAndNoticeIsNotEmitted() {
    IllegalStateException thirdParty = new IllegalStateException("SEGREDO-DO-TERCEIRO https://api.interna/x");
    var failing = new CapturingChatModel() {
      @Override
      public Flux<ChatResponse> stream(Prompt prompt) {
        return Flux.error(thirdParty);
      }
    };

    assertThatThrownBy(() -> formatterOver(failing).normalizeStream("{\"campos\":{}}").collectList().block())
        .isInstanceOf(AiIntegrationException.class)
        .hasMessageNotContaining("SEGREDO")
        .hasMessageNotContaining("api.interna")
        .hasRootCause(thirdParty);
  }

  @Test
  void modelFailureIsLoggedWithItsCause() {
    IllegalStateException thirdParty = new IllegalStateException("cota do modelo esgotada");
    CapturingChatModel failing = new CapturingChatModel() {
      @Override
      public Flux<ChatResponse> stream(Prompt prompt) {
        return Flux.error(thirdParty);
      }
    };

    try (CapturedLogs logs = new CapturedLogs()) {
      assertThatThrownBy(() -> formatterOver(failing).normalizeStream("{\"campos\":{}}").collectList().block())
          .isInstanceOf(AiIntegrationException.class);

      assertThat(logs.errors()).singleElement()
          .satisfies(event -> assertThat(event.getThrowableProxy().getMessage())
              .isEqualTo("cota do modelo esgotada"));
    }
  }
}
