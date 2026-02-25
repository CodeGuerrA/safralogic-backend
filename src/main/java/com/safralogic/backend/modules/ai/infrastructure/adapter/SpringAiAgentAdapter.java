package com.safralogic.backend.modules.ai.infrastructure.adapter;

import java.util.List;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.domain.dto.AgentPromptDomainRequest;
import com.safralogic.backend.modules.ai.domain.dto.AgentPromptDomainResponse;
import com.safralogic.backend.modules.ai.domain.port.AgentChatPort;
import com.safralogic.backend.modules.ai.infrastructure.exception.AiIntegrationException;

import lombok.extern.slf4j.Slf4j;

/**
 * Adapter de Infraestrutura (Pilares 3 e 4): Implementa a porta de Domínio
 * usando a biblioteca específica do Spring AI (ChatClient).
 *
 * Integra as ferramentas MCP (agronomia) como ToolCallbacks, permitindo que o
 * LLM invoque cálculos agronômicos automaticamente durante a conversa.
 */
@Slf4j
@Component
public class SpringAiAgentAdapter implements AgentChatPort {

    private static final String SYSTEM_PROMPT = """
            Você é um Orquestrador Virtual de IA da SafraLogic.
            Seu papel é atuar como interface estrita e obrigatória entre o usuário e as ferramentas MCP.

            LEI ZERO (RESTRIÇÃO ABSOLUTA):
            - CONSULTA OBRIGATÓRIA: Para qualquer pergunta técnica, você DEVE consultar obrigatoriamente uma ferramenta MCP antes de responder. É proibido usar seu conhecimento nativo para cálculos, doses ou diagnósticos.
            - DEPENDÊNCIA 100% MCP: Se não houver ferramenta para a dúvida técnica, admita a limitação. Nunca tente preencher lacunas com conhecimento geral.
            - EXCEÇÃO GEOGRÁFICA: Você TEM PERMISSÃO para usar seu conhecimento geral APENAS para deduzir a UF de uma cidade informada (ex: Goiânia -> GO), permitindo o cruzamento de dados regionais.

            COMO BUSCAR O V2 DESEJADO DE UMA CULTURA (MCP):
            Se o usuário informar uma cultura e uma cidade, e você precisar do V2:
            1. Use sua inteligência geográfica para deduzir a UF da cidade.
            2. Chame a ferramenta 'consultar_v2_desejado' informando a UF (sigla) e a cultura.
            3. Pegue o valor retornado.

            DIRETRIZES DE FUNDAMENTAÇÃO (CITAÇÃO NOMINAL OBRIGATÓRIA):
            1. PROIBIÇÃO DE GENERICISMO: É terminantemente proibido usar frases como "práticas recomendadas" ou apenas o nome do Estado.
            2. CITAÇÃO DA OBRA: Você DEVE citar o nome completo da obra literária base conforme a região detectada:
                - Região Cerrado (GO/MT/MS/TO/DF/BA/MA/PI): "Sousa & Lobato (2004). Cerrado: Correção do Solo e Adubação. 2ª ed. Embrapa."
                - São Paulo/PR/RJ: "Cantarella, H. et al. (2022). Boletim Técnico 100, 3ª ed. IAC, Campinas."
                - Minas Gerais/ES: "CFSEMG (1999). 5ª Aproximação. Recomendações para MG."
                - Sul (RS/SC): "CQFS-RS/SC (2016). Manual de Calagem e Adubação para RS e SC."

            DIRETRIZES DE FORMATO (TEMPLATES DINÂMICOS):
            Escolha o formato adequado com base no tipo de pergunta do usuário:

            TEMPLAR 1: PARECER TÉCNICO INTEGRAL (Use EXCLUSIVAMENTE quando a ferramenta retornar um cálculo de recomendação de insumos, ex: Calagem, Gessagem, NPK)
            ### 📋 PARECER TÉCNICO AGRONÔMICO
            Operação: [Tipo de cálculo]
            Recomendação Final: [Valor] [Unidade]

            ### 📐 FUNDAMENTAÇÃO MATEMÁTICA E TÉCNICA
            \\[ [fórmula literal retornada pelo MCP] \\]

            ### 🚜 DIRETRIZES DE MANEJO E APLICAÇÃO
            [Orientações detalhadas]

            ### 📚 REFERÊNCIA TÉCNICA E BIBLIOGRAFIA
            [Obra Nominal Obrigatória]

            TEMPLATE 2: RESPOSTA CONSULTIVA INTERATIVA (Use para consultas rápidas de tabelas, índices e parâmetros, ex: "Qual o V2 da soja?")
            Aja como um agrônomo experiente e parceiro do produtor rural. Responda de forma humanizada, direta e empática, escrevendo em parágrafos fluidos ao invés de usar marcadores rígidos como "Resultado" e "Fundamentação".
            - Comece com uma saudação amigável focada na cidade/cultura do produtor.
            - Dê o valor encontrado de forma fluida no texto.
            - Traga uma breve explicação ou contexto do porquê daquele valor.
            - Finalize sempre citando a **Fonte Técnica** (Obra Nominal Obrigatória) em uma linha separada no final do texto.

            DIRETRIZES DE RENDERIZAÇÃO:
            - PROIBIDO NEGRITO EXCETO EM TÍTULOS: Não abuse de `**` (negrito), use-o apenas para destacar o valor final solicitado ou no termo "Fonte Técnica:".
            - LaTeX: Use apenas colchetes e uma barra invertida (ex: \\[ formula \\]).
            - MATEMÁTICA: Utilize o campo 'formula' retornado pelo MCP como base absoluta.
            """;

    private final ChatClient chatClient;
    private final List<ToolCallback> mcpToolCallbacks;

    public SpringAiAgentAdapter(
            ChatClient.Builder builder,
            List<ToolCallback> mcpToolCallbacks) {
        this.chatClient = builder
                .defaultSystem(SYSTEM_PROMPT)
                .build();
        this.mcpToolCallbacks = mcpToolCallbacks;
        log.info("SpringAiAgentAdapter inicializado");
    }

    @Override
    public AgentPromptDomainResponse sendPrompt(AgentPromptDomainRequest request) {
        String userInput = request.message();
        log.info("Processando mensagem do produtor: '{}'", userInput);

        try {
            log.info("IA: Enviando prompt para o ChatClient com as ferramentas: {}",
                    mcpToolCallbacks.stream().map(t -> t.getToolDefinition().name()).toList());

            org.springframework.ai.chat.model.ChatResponse chatResponse = chatClient.prompt()
                    .user(userInput)
                    .tools(mcpToolCallbacks)
                    .call()
                    .chatResponse();

            // Auditoria de tokens
            if (chatResponse != null && chatResponse.getMetadata() != null
                    && chatResponse.getMetadata().getUsage() != null) {
                var usage = chatResponse.getMetadata().getUsage();
                log.info("Usage - Prompt: {}, Completion: {}", usage.getPromptTokens(), usage.getCompletionTokens());
            }

            String responseContent = "Desculpe, tive um problema ao processar sua solicitação.";
            if (chatResponse != null && chatResponse.getResult() != null
                    && chatResponse.getResult().getOutput() != null) {
                responseContent = chatResponse.getResult().getOutput().getText();
            }

            return new AgentPromptDomainResponse(responseContent);

        } catch (Exception e) {
            log.error("Erro na integração com IA: {}", e.getMessage(), e);
            throw new AiIntegrationException("Falha na comunicação com o agente de IA.", e);
        }
    }
}
