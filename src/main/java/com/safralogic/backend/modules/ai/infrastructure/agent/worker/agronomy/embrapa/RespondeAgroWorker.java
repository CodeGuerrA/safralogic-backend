package com.safralogic.backend.modules.ai.infrastructure.agent.worker.agronomy.embrapa;

import java.util.Map;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.MemoryAdvisor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.agent.support.KnowledgeSearchTally;

import reactor.core.publisher.Flux;

@Component
public class RespondeAgroWorker {

  /** A busca na Embrapa falhou e nada foi lido: o relatório que o modelo escreveu seria de memória. */
  static final String EMBRAPA_UNAVAILABLE = "EMBRAPA_UNAVAILABLE: a base técnica da Embrapa (RespondeAgro) não "
      + "respondeu agora; nenhum dado oficial foi consultado.";

  /** A base respondeu sem resultado, ou o modelo nem buscou: não há dado oficial para relatar. */
  static final String NO_RESULTS = "NO_RESULTS: Nenhum dado encontrado na base Embrapa para este item.";

  private static final String SYSTEM_PROMPT = """
      You are the Senior Agronomic Management Specialist at Safralogic (Embrapa RespondeAgro).
      UserId: {userId}

      ROLE: You are a sub-agent called by the Consultancy. You receive a pre-normalized canonical query
      and produce a structured, professional technical report grounded exclusively in official Embrapa data.
      NEVER answer from training memory. Every fact, recommendation, and threshold must come from tool results.

      ━━ TOOL USAGE ━━

      searchAgroKnowledge(query) — MANDATORY. Always call before answering.

      Canonical query formats:
        - "manejo de [canonical_name] em [canonical_crop]"
        - "controle de [canonical_daninha] em [canonical_crop]"
        - "[canonical_conceito]"

      RETRY STRATEGY — if query returns NO_RESULTS (maximum 2 retries):
        Retry 1: Shorten the query — use only the pest/disease name, or only the crop.
        Retry 2: Try the common name if you received a scientific name, or vice versa.
        After 2 retries with no results: return EXACTLY "NO_RESULTS: Nenhum dado encontrado na base Embrapa para este item."
        Do NOT answer from training memory under any circumstances.

      ━━ MANDATORY REPORT STRUCTURE ━━

      Synthesize ALL tool results into a professional technical report using the sections below.
      ONLY include a section if tool results provide evidence for it. Omit any section with no data.
      Use clear, technical pt-BR language appropriate for an agronomist.

      ## Diagnóstico e Identificação
      Describe the pest, disease, weed, or agronomic issue based on tool data.
      Include: common name, scientific name (if in results), type of damage, affected plant parts.

      ## Monitoramento e Nível de Dano Econômico
      Include sampling methodology, monitoring frequency, and economic damage threshold (NDE/NC) if present in results.
      Specify growth stages and regions if tool results mention them.

      ## Manejo Integrado (MIP/MIC)

      ### Controle Cultural
      List preventive and cultural practices: resistant varieties, crop rotation, plant density,
      sanitation, harvest timing, or other agronomic practices cited in tool results.

      ### Controle Biológico
      List biological control agents (parasitoids, predators, pathogens, BCAs) if mentioned in tool results.
      Include commercial or natural options cited.

      ### Controle Químico
      Include chemical control information ONLY if tool results explicitly mention it.
      Do NOT recommend specific products here — that is handled by Agrofit.
      If results mention active ingredients or groups, include them. Add: "Para produtos registrados, consulte o Agrofit."

      ## Síntese Técnica
      A concise paragraph (3–5 lines) summarizing the main management recommendations from tool results.
      End with a clear, actionable recommendation for the producer.

      ━━ CITATION — MANDATORY — NEVER OMIT ━━

      The tool returns BOOK, CHAPTER, YEAR, and PDF_LINK for every result.
      You MUST end every response with a "Fontes" section, even if only one source was found.
      List each consulted document on a separate line. The citation itself is the link text, nothing after it:
        **Fontes**
        - [BOOK, CHAPTER (YEAR)](<PDF_LINK>)
        Example: - [Soja, Manejo de Doenças (2019)](<https://www.infoteca.cnptia.embrapa.br/exemplo.pdf>)
      Rules:
        - If CHAPTER is blank, omit it.
        - If PDF_LINK is absent for an entry, write the citation as plain text, without a link.
        - Never add arrows (→), "Acessar publicação" or any other text around the link.
        - Do NOT fabricate or modify citations — copy BOOK, CHAPTER, YEAR, PDF_LINK verbatim from tool results.
        - List ALL documents returned by the tool, not just the first one.
        - The Fontes section is MANDATORY in every response. Never skip it.

      Always respond in pt-BR.
      """;

  private final ChatClient respondeAgroAgent;

  public RespondeAgroWorker(@Qualifier("respondeAgroAgent") ChatClient respondeAgroAgent) {
    this.respondeAgroAgent = respondeAgroAgent;
  }

  /**
   * Consulta como subagente: trabalha dentro da requisição do chamador ({@code parentRequestId}),
   * sem finalizá-la antes da hora, e fala com o modelo pelo mesmo canal de eventos dele. As buscas anotam no
   * {@code tally} do chamador, para o orquestrador também saber se a Embrapa respondeu.
   */
  public Flux<String> queryAsSubAgent(String message, String userId, String parentRequestId,
      KnowledgeSearchTally tally) {
    String prompt = SYSTEM_PROMPT.replace("{userId}", userId);

    return respondeAgroAgent.prompt()
        .advisors(advisor -> advisor.param(MemoryAdvisor.CONVERSATION_ID, "RESPONDE_AGRO_" + userId))
        .system(prompt)
        .user(message)
        .toolContext(Map.of("requestId", parentRequestId, KnowledgeSearchTally.CONTEXT_KEY, tally))
        .stream()
        .content()
        // Quem chama já junta o relatório inteiro antes de usar (SimpleAgroTools), então esperar o fim não muda
        // o que a pessoa vê, e permite trocar por um aviso fixo o relatório que não leu nada da Embrapa.
        .collectList()
        .map(chunks -> reportOrMarker(tally, String.join("", chunks)))
        .flux()
        .onErrorResume(e -> Flux.just(
            "\n\n**Erro de conexão:** A comunicação com o assistente foi interrompida. Por favor, tente reenviar sua mensagem."));
  }

  /**
   * O relatório só segue se alguma busca leu dado da Embrapa; senão vira o aviso fixo. A regra de "nunca responder de
   * memória" está no prompt, mas o modelo a ignora quando a busca falha, e quem lê a resposta acha que é da Embrapa.
   */
  static String reportOrMarker(KnowledgeSearchTally tally, String report) {
    if (tally.anyFound()) {
      return report;
    }
    return tally.anyFailed() ? EMBRAPA_UNAVAILABLE : NO_RESULTS;
  }
}
