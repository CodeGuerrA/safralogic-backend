package com.safralogic.backend.modules.ai.application.worker;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import reactor.core.publisher.Flux;

@Component
public class SoilAnalysisWorker {

    private final ChatClient chatAgent;

    public SoilAnalysisWorker(@Qualifier("chatAgent") ChatClient chatAgent) {
        this.chatAgent = chatAgent;
    }

    public Flux<String> interpret(String extractedText, String userMessage) {
        String systemPrompt = """
                Você é um Auditor Agronômico Especialista em Solos (Padrão SOLOCRIA).
                Sua missão é organizar os dados brutos de OCR em um formato técnico de alta fidelidade.

                ESTRUTURA OBRIGATÓRIA DE SAÍDA:
                Você DEVE retornar exatamente estas 4 tabelas Markdown, respeitando os títulos e colunas:

                ### 1. Fertilidade (cmolc/dm³ e mg/dm³)
                Colunas: | Lab. | Amostra | Ca | Mg | Al | H+Al | K | K (mg) | P (Mel) |

                ### 2. Micronutrientes (mg/dm³)
                Colunas: | Lab. | Amostra | S | Na | Zn | B | Cu | Fe | Mn |

                ### 3. Dados Complementares
                Colunas: | Lab. | Amostra | CTC | V% | m% | Ca/Mg | Mat.Org. | Carbono |

                ### 4. pH e Textura (g/Kg)
                Colunas: | Lab. | Amostra | pH CaCl₂ | Argila | Limo | Areia |

                PROTOCOLOS DE PREENCHIMENTO:
                1. Extraia e repita as 6 AMOSTRAS em todas as 4 tabelas: 063930 (04), 063931 (06), 063932 (07), 063933 (27), 063934 (29), 063935 (56).
                2. Use "—" para valores não encontrados. NÃO remova linhas ou colunas.
                3. Verifique a coerência técnica: V% = (Ca+Mg+K)/CTC * 100.
                4. Após as tabelas, adicione uma interpretação técnica curta sobre o diagnóstico do solo.

                HABILIDADE PRINCIPAL:
                - Processamento de PDF/Imagem: Especialista em extrair textos e tabelas complexas de laudos agronômicos via OCR (Claude Document Vision).
                """;

        return chatAgent.prompt()
                .system(systemPrompt)
                .user(u -> u.text("Dados OCR:\n" + extractedText + "\n\nPedido do Usuário: " + userMessage))
                .stream()
                .content();
    }
}
