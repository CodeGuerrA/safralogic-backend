package com.safralogic.backend.modules.ai.application.worker;

import java.util.Base64;
import reactor.core.publisher.Flux;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.content.Media;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Component;
import org.springframework.util.MimeType;

@Component
public class OcrWorker {

    private final ChatClient ocrAgent;

    public OcrWorker(@Qualifier("ocrAgent") ChatClient ocrAgent) {
        this.ocrAgent = ocrAgent;
    }

    public Flux<String> extractTextStream(String fileBase64, String mimeType, String userMessage) {
        if (fileBase64 == null || fileBase64.isEmpty()) {
            return Flux.empty();
        }

        byte[] fileBytes = Base64.getDecoder().decode(fileBase64);

        String systemPrompt = """
                Você é o Especialista em Vision e Documentos da Safralogic.
                Sua missão é realizar a extração de alta fidelidade de laudos técnicos.

                TAREFA: Extrair TODOS os dados e entregar exatamente estas 4 tabelas Markdown:

                ### 1. Fertilidade (cmolc/dm³ e mg/dm³)
                Colunas: | Lab. | Amostra | Ca | Mg | Al | H+Al | K | K (mg) | P (Mel) |

                ### 2. Micronutrientes (mg/dm³)
                Colunas: | Lab. | Amostra | S | Na | Zn | B | Cu | Fe | Mn |

                ### 3. Dados Complementares
                Colunas: | Lab. | Amostra | CTC | V% | m% | Ca/Mg | Mat.Org. | Carbono |

                ### 4. pH e Textura (g/Kg)
                Colunas: | Lab. | Amostra | pH CaCl₂ | Argila | Limo | Areia |

                REGRAS DE OURO:
                1. Use "—" para valores não encontrados. NÃO oculte colunas ou linhas.
                2. Verifique a coerência técnica: V% = (Ca+Mg+K)/CTC * 100.
                """;

        return ocrAgent.prompt()
                .system(systemPrompt)
                .user(u -> u
                        .text(userMessage)
                        .media(new Media(MimeType.valueOf(mimeType), new ByteArrayResource(fileBytes))))
                .stream()
                .content();
    }
}
