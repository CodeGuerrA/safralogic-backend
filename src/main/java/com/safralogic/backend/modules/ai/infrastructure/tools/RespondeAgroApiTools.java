package com.safralogic.backend.modules.ai.infrastructure.tools;

import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.respondeAgro.RespondeAgro;
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.respondeAgro.RespondeAgroApiResult;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;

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
    @Tool(description = "MANDATORY: Official Embrapa technical knowledge base — RespondeAgro (500 Perguntas 500 Respostas). "
            + "Returns Q&A pairs from official Embrapa publications with book title, chapter, and year for citation. "
            + "Use for: pest/disease diagnosis, management guidelines, IPM/MIP protocols, soil science, nutrition, "
            + "crop biology, economic damage thresholds, biological control, and preventive measures. "
            + "QUERY FORMAT for pest/disease management: 'manejo de [nome_cientifico_ou_comum] em [cultura]' "
            + "  (e.g. 'manejo de Chrysodeixis includens em Soja', 'manejo de ferrugem asiática em soja'). "
            + "QUERY FORMAT for general topics: '[conceito_tecnico]' "
            + "  (e.g. 'calagem do solo', 'adubação nitrogenada milho', 'rotação de culturas'). "
            + "If first query returns no results, retry with a shorter or more generic term. "
            + "NEVER answer agricultural questions from training memory. Always call this tool first.")
    public String searchAgroKnowledge(String query, ToolContext toolContext) {
        log.debug("Searching RespondeAgro for: '{}'", query);

        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"searchAgroKnowledge\"}");

        try {
            List<RespondeAgroApiResult> results = respondeAgro.search(query, MAX_RESULTS);

            if (results.isEmpty()) {
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchAgroKnowledge\"}");
                return "NO_RESULTS: No official data found in RespondeAgro knowledge base for query: " + query;
            }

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
                sb.append("ORIGINAL_QUESTION: ").append(r.question()).append("\n");
                sb.append("TECHNICAL_ANSWER: ").append(r.answer()).append("\n\n");
            }

            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchAgroKnowledge\"}");
            return sb.toString().trim();
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"searchAgroKnowledge\"}");
            throw e;
        }
    }

}
