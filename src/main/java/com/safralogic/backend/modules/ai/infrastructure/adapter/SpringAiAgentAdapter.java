package com.safralogic.backend.modules.ai.infrastructure.adapter;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.domain.dto.AgentPromptDomainRequest;
import com.safralogic.backend.modules.ai.domain.dto.AgentPromptDomainResponse;
import com.safralogic.backend.modules.ai.domain.port.AgentChatPort;
import com.safralogic.backend.modules.ai.infrastructure.exception.AiIntegrationException;

import lombok.extern.slf4j.Slf4j;

/**
 * Adapter de Infraestrutura (Pilares 3 e 4): Implementa a porta de Domínio
 * usando
 * a biblioteca específica do Spring AI (ChatClient).
 * É responsável pela comunicação HTTP externa e por converter exceções técnicas
 * do ecossistema do Spring em exceções puras de Domínio
 * (AiIntegrationException).
 */
@Slf4j
@Component
public class SpringAiAgentAdapter implements AgentChatPort {

    private final ChatClient chatClient;

    public SpringAiAgentAdapter(ChatClient.Builder builder) {
        this.chatClient = builder.build();
    }

    @Override
    public AgentPromptDomainResponse sendPrompt(AgentPromptDomainRequest request) {
        // [1] Log de debug indicando que a execução chegou na camada de infraestrutura
        log.debug("Enviando prompt via Spring AI adapter");
        try {
            // [2] Comunica-se com a IA usando o ChatClient do Spring AI (Framework)
            // request.message() extrai a string pura do nosso objeto de Domínio
            org.springframework.ai.chat.model.ChatResponse chatResponse = chatClient.prompt()
                    .user(request.message())
                    .call()
                    .chatResponse();

            // [3] Verifica se a resposta contém os metadados de auditoria de uso (Tokens)
            if (chatResponse != null && chatResponse.getMetadata() != null
                    && chatResponse.getMetadata().getUsage() != null) {
                // [4] Extrai os tokens gastos e faz o log para auditoria de custos/uso
                var usage = chatResponse.getMetadata().getUsage();
                log.info("Tokens IA utilizados - Prompt: {}, Resposta: {}, Total: {}",
                        usage.getPromptTokens(),
                        usage.getCompletionTokens(),
                        usage.getTotalTokens());
            }

            // [5] Instancia um fallback caso a IA responda vazio ou null
            String responseContent = "Desculpe, não consegui formular uma resposta no momento.";

            // [6] Se tudo deu certo, extrai o conteúdo do texto da primeira geração
            // (getOutput().getText())
            if (chatResponse != null && chatResponse.getResult() != null
                    && chatResponse.getResult().getOutput() != null) {
                responseContent = chatResponse.getResult().getOutput().getText();
            }

            // [7] Encapsula a String gerada no nosso objeto puro de Domínio (Porta de
            // saída)
            return new AgentPromptDomainResponse(responseContent);

        } catch (Exception e) {
            // [8] Qualquer erro que estoure do Spring AI (Timeout, chave invalida) cai aqui
            // [9] Logamos o erro com stacktrace pra debug técnico
            log.error("Erro ao comunicar com a API de IA: erro={}", e.getMessage(), e);

            // [10] Lançamos nossa Exceção de Domínio personalizada escondendo do resto da
            // aplicação
            // que estragou foi o "Spring AI", passando só que houve uma "Falha de
            // Integração"
            throw new AiIntegrationException("Falha na integração com API de IA.", e);
        }
    }
}
