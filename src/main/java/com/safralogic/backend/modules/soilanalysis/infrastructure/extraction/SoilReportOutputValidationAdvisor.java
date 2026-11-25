package com.safralogic.backend.modules.soilanalysis.infrastructure.extraction;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.BaseAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.converter.BeanOutputConverter;

import com.safralogic.backend.modules.soilanalysis.domain.dto.ExtractedSoilReport;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;

/**
 * Confere se a resposta do modelo vira um ExtractedSoilReport e, se não virar,
 * pede de novo com o motivo anexado à mensagem do usuário — o mesmo laço do
 * StructuredOutputValidationAdvisor do Spring AI, com outro critério.
 *
 * Por que não o advisor da biblioteca (1.1.3): o schema que ele gera marca todo
 * campo como obrigatório e não-nulo, e ele valida o texto cru, sem tirar o
 * bloco ```json. Laudo correto com Na, SMP ou índices ausentes (null) e resposta
 * em bloco de código eram retentados até o limite — 3 chamadas com o PDF
 * inteiro para um laudo que já estava certo. O builder da 1.1.3 não aceita
 * schema próprio. Aqui a validação é o próprio BeanOutputConverter que o
 * .responseEntity() do adapter usa depois: inválido é exatamente o que faria a leitura falhar
 * (JSON malformado, tipo errado, unidade fora do enum), mais a ausência de
 * layers, sem a qual não há o que gravar.
 *
 * Esgotadas as retentativas, devolve a última resposta como veio: o .responseEntity()
 * falha com o erro de sempre e quem chamou decide (o adapter cai para imagens).
 * Erro da API não passa por aqui como resposta — propaga sem retentativa.
 */
@Slf4j
public class SoilReportOutputValidationAdvisor implements CallAdvisor {

    /** Mesma posição do advisor da biblioteca: antes da chamada ao modelo. */
    private static final int ORDER = BaseAdvisor.LOWEST_PRECEDENCE - 2000;

    private final BeanOutputConverter<ExtractedSoilReport> converter =
            new BeanOutputConverter<>(ExtractedSoilReport.class);
    private final int maxRetries;

    public SoilReportOutputValidationAdvisor(int maxRetries) {
        if (maxRetries < 0) {
            throw new IllegalArgumentException("maxRetries não pode ser negativo: " + maxRetries);
        }
        this.maxRetries = maxRetries;
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        int maxAttempts = maxRetries + 1;
        ChatClientRequest attemptRequest = request;
        ChatClientResponse response = null;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            response = chain.copy(this).nextCall(attemptRequest);
            String problem = findProblem(response.chatResponse());
            if (problem == null) {
                if (attempt > 1) {
                    log.info("Saída do modelo corrigida na retentativa: tentativa={}/{}", attempt, maxAttempts);
                }
                return response;
            }
            log.warn("Saída do modelo fora do contrato do laudo: tentativa={}/{} motivo={}",
                    attempt, maxAttempts, problem);
            // A correção parte sempre do pedido original, para não se acumular.
            attemptRequest = withCorrection(request, problem);
        }
        log.warn("Retentativas esgotadas: a leitura segue com a última resposta do modelo");
        return response;
    }

    /** null quando a resposta é um laudo legível; senão, o motivo em uma frase. */
    private String findProblem(ChatResponse chatResponse) {
        String text = chatResponse == null || chatResponse.getResult() == null
                || chatResponse.getResult().getOutput() == null
                ? null
                : chatResponse.getResult().getOutput().getText();
        if (text == null || text.isBlank()) {
            return "the answer was empty";
        }
        try {
            ExtractedSoilReport report = converter.convert(text);
            return report.layers() == null ? "the \"layers\" array is missing" : null;
        } catch (RuntimeException e) {
            // Desde o Spring AI 2.0 o conversor usa Jackson 3: a falha de leitura chega como JacksonException,
            // direta ou embrulhada.
            for (Throwable cause = e; cause != null; cause = cause.getCause() == cause ? null : cause.getCause()) {
                if (cause instanceof JacksonException parse) {
                    return parse.getOriginalMessage();
                }
            }
            throw e;
        }
    }

    private static ChatClientRequest withCorrection(ChatClientRequest original, String problem) {
        String correction = "Your previous answer could not be read as the requested JSON: " + problem
                + ". Answer again with only the JSON object in the requested format.";
        return original.mutate()
                .prompt(original.prompt().augmentUserMessage(user -> user.mutate()
                        .text(user.getText() + System.lineSeparator() + correction)
                        .build()))
                .build();
    }

    @Override
    public String getName() {
        return "SoilReportOutputValidationAdvisor";
    }

    @Override
    public int getOrder() {
        return ORDER;
    }
}
