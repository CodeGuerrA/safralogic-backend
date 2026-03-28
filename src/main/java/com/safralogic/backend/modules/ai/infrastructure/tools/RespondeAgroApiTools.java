package com.safralogic.backend.modules.ai.infrastructure.tools;

import java.util.List;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.respondeAgro.RespondeAgro;
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.respondeAgro.RespondeAgroApiResult;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * RespondeAgroApiTools: Ferramenta (Tool) que o LLM pode invocar para buscar
 * conhecimento técnico oficial na base RespondeAgro da Embrapa.
 *
 * A API Responde Agro oferece um mecanismo de busca sobre obras da Coleção
 * 500 Perguntas 500 Respostas da Embrapa, desenvolvida em parceria com a IZagro
 * e disponível na Plataforma AgroAPI Embrapa (http://www.embrapa.br/agroapi).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RespondeAgroApiTools {

    /**
     * MAX_RESULTS: Limite de resultados por busca.
     * 4 resultados garantem contexto suficiente sem sobrecarregar o context window da IA.
     */
    private static final int MAX_RESULTS = 4;

    /**
     * respondeAgro: Serviço que encapsula autenticação e chamadas HTTP à AgroAPI.
     */
    private final RespondeAgro respondeAgro;

    /**
     * searchAgroKnowledge: O LLM lê a @Tool.description para decidir quando invocar
     * esta ferramenta. O retorno estruturado inclui livro, capítulo e ano para que
     * o LLM possa citar a fonte corretamente na resposta ao usuário.
     */
    @Tool(description = "MANDATORY: Search Embrapa's RespondeAgro knowledge base for technical agricultural Q&A. "
            + "You MUST call this tool for ANY question about crops, soil, pests, diseases, fertilization, "
            + "irrigation, livestock, or any farming practice — no exceptions. "
            + "NEVER answer agricultural questions from your own knowledge. Always search first.")
    public String searchAgroKnowledge(String query) {
        log.debug("Searching RespondeAgro for: '{}'", query);

        // Delega a busca ao serviço RespondeAgro, que cuida de token e HTTP
        List<RespondeAgroApiResult> results = respondeAgro.search(query, MAX_RESULTS);

        // Sem resultados: sinaliza para o LLM não inventar uma resposta
        if (results.isEmpty()) {
            return "NO_RESULTS: No official data found in RespondeAgro knowledge base for query: " + query;
        }

        // Monta o relatório estruturado que o LLM vai consumir.
        // Inclui BOOK, CHAPTER e YEAR para que o LLM cite a fonte na resposta final.
        StringBuilder sb = new StringBuilder();
        sb.append("Technical Q&A results from RespondeAgro knowledge base (Embrapa):\n\n");

        for (int i = 0; i < results.size(); i++) {
            RespondeAgroApiResult r = results.get(i);

            sb.append("--- Result [").append(i + 1).append("] ---\n");
            sb.append("BOOK: ").append(r.book() != null ? r.book() : "Embrapa publication");
            if (r.chapter() != null && !r.chapter().isBlank())
                sb.append(" | CHAPTER: ").append(r.chapter());
            sb.append(" | YEAR: ").append(r.year()).append("\n");
            sb.append("ORIGINAL_QUESTION: ").append(r.question()).append("\n");
            sb.append("TECHNICAL_ANSWER: ").append(r.answer()).append("\n\n");
        }

        return sb.toString().trim();
    }
}
