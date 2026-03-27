package com.safralogic.backend.modules.ai.infrastructure.tools;

import java.util.List;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.RespondeAgro;
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.RespondeAgroApiResult;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 🚀 RespondeAgroApiTools: O "Canivete Suíço" Agrícola da nossa IA.
 *
 * Esta classe NÃO é um serviço comum. Ela é uma ferramenta (Tool) que o
 * "cérebro" da IA (LLM)
 * pode decidir usar quando percebe que a pergunta do usuário exige conhecimento
 * técnico oficial
 * da Embrapa.
 */
@Slf4j
@Component
@RequiredArgsConstructor // Cria automaticamente o construtor para os campos 'final'
public class RespondeAgroApiTools {

    /**
     * MAX_RESULTS: O filtro de "bom senso".
     * Definimos 4 resultados para garantir que a IA tenha informação suficiente
     * para ser precisa,
     * mas não tanta que "estoure" a memória (context window) ou fique lenta demais.
     */
    private static final int MAX_RESULTS = 4;

    /**
     * respondeAgro: Nossa ponte para o mundo externo.
     * Este serviço cuida de toda a complexidade de tokens e chamadas HTTP.
     */
    private final RespondeAgro respondeAgro;

    /**
     * 🧠 searchAgroKnowledge: O portal de busca técnica.
     *
     * @Tool.description: É aqui que a mágica acontece. A IA lê este texto em inglês
     *                    para
     *                    decidir se deve ou não chamar este código. Estamos dizendo
     *                    a ela:
     *                    "Se falarem de pragas, adubação ou qualquer prática
     *                    agrícola, USE ESTA FERRAMENTA!"
     */
    @Tool(description = "Search Embrapa's RespondeAgro knowledge base for technical agricultural Q&A. "
            + "Use for questions about crops, soil management, pests, diseases, fertilization, irrigation, "
            + "livestock, and any farming practices. Returns official answers from Embrapa researchers. "
            + "Always use this tool before answering agricultural technical questions.")
    public String searchAgroKnowledge(String query) {
        // Logamos para que, no console, possamos ver exatamente o que a IA está
        // pesquisando
        log.debug("Executando busca na AgroAPI para o termo: '{}'", query);

        // Delegamos a busca real para o serviço RespondeAgro.
        // Note que passamos a 'query' (pergunta) e o 'MAX_RESULTS' (limite).
        List<RespondeAgroApiResult> results = respondeAgro.search(query, MAX_RESULTS);

        // Caso o termo de busca não retorne nada na Embrapa, avisamos a IA.
        // Assim, ela não tenta "inventar" uma resposta e pode admitir que não encontrou
        // dados oficiais.
        if (results.isEmpty()) {
            return "Atenção IA: Nenhum resultado oficial foi encontrado na base RespondeAgro para: " + query;
        }

        // Se chegamos aqui, temos dados! Vamos montar um relatório estruturado para a
        // IA "ler".
        StringBuilder sb = new StringBuilder();
        sb.append("Resultado da consulta técnica na base RespondeAgro (Embrapa):\n\n");

        for (int i = 0; i < results.size(); i++) {
            RespondeAgroApiResult r = results.get(i);

            // Formatamos cada item como se fosse uma "ficha técnica"
            sb.append("--- Fonte [").append(i + 1).append("] ---\n");
            sb.append("📚 Publicação: ").append(r.book());
            if (r.chapter() != null)
                sb.append(" | Capítulo: ").append(r.chapter());
            sb.append(" (").append(r.year()).append(")\n");

            // 'Q' de Question e 'A' de Answer. A IA usa esses campos para formular a
            // resposta final.
            sb.append("❓ Pergunta Original: ").append(r.question()).append("\n");
            sb.append("✅ Resposta Técnica: ").append(r.answer()).append("\n\n");
        }

        // O retorno deste método é o que a IA consome.
        // Ela pegará este texto, processará e responderá ao usuário de forma amigável
        // em pt-BR.
        return sb.toString().trim();
    }
}
