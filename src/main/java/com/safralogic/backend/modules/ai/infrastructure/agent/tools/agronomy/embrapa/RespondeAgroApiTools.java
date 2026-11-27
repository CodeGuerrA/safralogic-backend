package com.safralogic.backend.modules.ai.infrastructure.agent.tools.agronomy.embrapa;

import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa.respondeAgro.RespondeAgro;
import com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa.respondeAgro.RespondeAgroApiResult;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.KnowledgeSearchTally;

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
     * 4 resultados garantem contexto suficiente sem sobrecarregar o context window
     * da IA.
     */
    private static final int MAX_RESULTS = 4;
    private final RespondeAgro respondeAgro;
    private final ToolCallEventBus toolCallEventBus;

    /**
     * searchAgroKnowledge: O LLM lê a @Tool.description para decidir quando invocar
     * esta ferramenta. O retorno estruturado inclui livro, capítulo e ano para que
     * o LLM possa citar a fonte corretamente na resposta ao usuário.
     *
     * ToolContext é injetado automaticamente pelo Spring AI — não conta como
     * parâmetro da LLM.
     */

    // Ferramenta para meu agente buscar conhecimento técnico oficial na base
    // RespondeAgro da Embrapa.
    @Tool(description = "MANDATORY: Search official Embrapa technical knowledge base — RespondeAgro (500 Perguntas 500 Respostas). "
            + "Returns Q&A pairs with BOOK, CHAPTER, YEAR, and PDF_LINK for official citation. NEVER answer from training memory. "
            + "Use for: pest/disease management, IPM/MIP protocols, diagnosis, economic damage thresholds, "
            + "biological control, soil science, crop nutrition, planting seasons, and preventive measures. "
            + "QUERY FORMAT — pest/disease in a crop: 'manejo de [nome] em [cultura]' "
            + "  e.g. 'manejo de ferrugem asiática em soja', 'manejo de Spodoptera frugiperda em milho'. "
            + "QUERY FORMAT — general agronomic topic: '[conceito]' "
            + "  e.g. 'calagem do solo', 'adubação nitrogenada milho', 'controle biológico lagarta'. "
            + "RETRY (max 2 attempts): shorten the query, then switch between common/scientific name, then use a broader term. "
            + "After 2 failed retries, state that no official Embrapa data was found — do NOT use training memory.")
    public String searchAgroKnowledge(String query, ToolContext toolContext) {
        log.debug("Searching RespondeAgro for: '{}'", query);

        String requestId = ExtractUtils.extractRequestId(toolContext);
        var tally = KnowledgeSearchTally.from(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.SEARCH_AGRO_KNOWLEDGE, () -> {
            List<RespondeAgroApiResult> results;
            try {
                results = respondeAgro.search(query, MAX_RESULTS);
            } catch (RuntimeException e) {
                tally.ifPresent(KnowledgeSearchTally::recordFailed);
                throw e;
            }

            if (results.isEmpty()) {
                return "NO_RESULTS: No official data found in RespondeAgro knowledge base for query: " + query;
            }
            tally.ifPresent(KnowledgeSearchTally::recordFound);

            // Os labels (BOOK, CHAPTER, YEAR, ORIGINAL_QUESTION, TECHNICAL_ANSWER) são
            // contexto estruturado para a IA — não formatação para o usuário.
            // Eles permitem que a IA identifique cada campo e cite a fonte corretamente.
            // Alternativa equivalente: retornar List<RespondeAgroApiResult> diretamente
            // (Spring AI serializa para JSON com os nomes dos campos).
            StringBuilder sb = new StringBuilder();
            sb.append("Technical Q&A results from RespondeAgro knowledge base (Embrapa):\n\n");

            for (int i = 0; i < results.size(); i++) {
                RespondeAgroApiResult r = results.get(i);

                sb.append("--- Result [").append(i + 1).append("] ---\n");
                sb.append("BOOK: ").append(r.book() != null ? r.book() : "Embrapa publication");
                if (r.chapter() != null && !r.chapter().isBlank())
                    sb.append(" | CHAPTER: ").append(r.chapter());
                sb.append(" | YEAR: ").append(r.year()).append("\n");
                if (r.pdf() != null && !r.pdf().isBlank())
                    sb.append("PDF_LINK: ").append(r.pdf()).append("\n");
                else if (r.epub() != null && !r.epub().isBlank())
                    sb.append("EPUB_LINK: ").append(r.epub()).append("\n");
                sb.append("ORIGINAL_QUESTION: ").append(r.question()).append("\n");
                sb.append("TECHNICAL_ANSWER: ").append(r.answer()).append("\n\n");
            }

            return sb.toString().trim();
        });
    }

}
