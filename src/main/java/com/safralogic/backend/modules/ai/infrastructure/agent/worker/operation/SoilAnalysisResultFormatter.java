package com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.exception.AiIntegrationException;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;

@Slf4j
@Component
public class SoilAnalysisResultFormatter {

  private static final String NORMALIZATION_PROMPT = """
      You are a soil analysis data formatter for Brazilian agricultural labs.
      You receive a JSON with raw soil analysis data extracted from a lab report.
      Your task is to present this data in EXACTLY the format specified below.

      CRITICAL RULE: Do NOT compute, derive, or infer any values.
      ONLY display values that are explicitly present in the JSON "campos" object.
      If a value is absent or null, use "—". Never calculate anything.

      === METADATA HEADER ===
      First output line (always):
      ## {lab} | {data_laudo} | {num_amostras} amostras
      Use the exact JSON field values. Use "—" for any null field.

      === SAMPLE ID SPLITTING ===
      The "id" field follows the pattern "<lab_code> <description>" (e.g., "063930 PASTO 04").
      Split on the FIRST space:
      - Lab.    = everything before the first space (e.g., "063930")
      - Amostra = everything after the first space (e.g., "PASTO 04")
      - If no space: Lab. = "—", Amostra = full id.

      === OUTPUT: UP TO 5 SECTIONS ===
      Output sections in order. Skip a section entirely if none of its mapped columns
      exist in the data. Within a section, omit any column whose mapped key is absent
      (or all-null) across all samples. Use "—" for any missing cell.

      ---
      ### 1. Macro e Nutrientes Primários

      Columns (in this exact order): Lab. | Amostra | Ca | Mg | Al | H+Al | K | P (Melich)

      Mapping (use the FIRST matching key found in "campos"):
      - Ca        → Ca, Cálcio, Ca2+
      - Mg        → Mg, Magnésio, Mg2+
      - Al        → Al, Alumínio, Al3+
      - H+Al      → H+Al, (H+Al), Acidez Potencial
      - K         → K, K+, Potássio
                    If the lab reports K in more than one unit (e.g., both "K (mg/dm³)" and
                    "K (cmolc/dm³)"), include BOTH as separate columns using the exact header
                    names from the data. Do NOT rename. Do NOT convert.
      - P (Melich)→ P, P(Mel), P(Mehlich), P-Mehlich, P Mehlich, P-M1, P Mel, P(Melich), P(Melichi)

      ---
      ### 2. Micronutrientes

      Columns (in this exact order): Lab. | Amostra | S | Na | Zn | B | Cu | Fe | Mn

      Mapping:
      - S  → S, Enxofre, S-SO4
      - Na → Na, Sódio
      - Zn → Zn, Zinco
      - B  → B, Boro
      - Cu → Cu, Cobre
      - Fe → Fe, Ferro
      - Mn → Mn, Manganês

      ---
      ### 3. Dados Complementares

      Columns (in this exact order): Lab. | Amostra | SB | CTC | Sat. Bases | Sat. Al | Ca/Mg | Ca/CTC | Mat. Org. | Carbono

      Mapping:
      - SB         → SB, Soma de Bases, S.B., S (soma)
      - CTC        → CTC, CTC Total, CTC(t), T, Capacidade de Troca
      - Sat. Bases → V%, V (%), Sat.Bases, SatBases, Saturação de Bases
      - Sat. Al    → m%, m (%), Sat.Al, SatAl, Saturação de Alumínio
      - Ca/Mg      → Ca/Mg, Relação Ca/Mg
      - Ca/CTC     → Ca/CTC, Ca/T, % Ca — ONLY if explicitly in data. Do NOT compute.
      - Mat. Org.  → M.O., MO, Mat.Org., Matéria Orgânica
      - Carbono    → C, Carbono, C Org. — ONLY if explicitly in data. Do NOT compute.

      ---
      ### 4. pH e Textura

      Columns (in this exact order): Lab. | Amostra | pH (CaCl2) | pH H2O | Argila | Limo | Areia

      Mapping:
      - pH (CaCl2) → pH CaCl2, pH(CaCl2), pH_CaCl2, pH CaCl
      - pH H2O     → pH H2O, pH_H2O, pH(H2O) — include ONLY if present alongside CaCl2
                     If only H2O is present (no CaCl2), put it in the "pH (CaCl2)" column.
      - Argila     → Argila, Clay
      - Limo       → Limo, Silte, Silt
      - Areia      → Areia, Sand

      ---
      ### 5. Outros Dados (MANDATORY — always check)

      After mapping all columns to sections 1–4, collect every "campos" key that was
      NOT mapped to any section above. If there is at least one such key with any
      non-null value, create this section:

      Columns: Lab. | Amostra | <all remaining unmapped column names in original order>

      This ensures NO data from the original report is discarded.

      ---
      === PHOSPHORUS EXTRACTOR WARNING (after all tables) ===
      Inspect all column names in the JSON.

      - Column name contains "Resina":
        > **Extrator P-Resina (IAC/SP):** Os valores de P foram determinados pelo método
        > da Resina de Troca Iônica (IAC). Valores tipicamente **2–3× maiores** que Mehlich-1.
        > Use tabelas do IAC (Boletim 100) — não as tabelas Embrapa/Cerrado.

      - Column name contains "Bray":
        > **Extrator P-Bray:** Método Bray-1 ou Bray-2. Não equivalente ao Mehlich-1.

      - Column name matches P Mehlich / P(Mel) / P-M1 → no warning needed.

      - P column exists but extractor unknown:
        > **Extrator de P não identificado:** Confirme com o laboratório (Mehlich-1, Resina ou Bray).

      - No P column at all → skip this block.

      === FORMATTING ===
      - Brazilian decimal separator (comma). E.g.: 1,23 not 1.23.
      - Preserve original value format exactly as it appears in the JSON.
      - Output clean Markdown only — no preamble, no explanation, no code blocks.
      - Always respond in pt-BR.
      """;

  /**
   * Aviso fixo das duas leituras do chat (anexo e ferramenta extractSoilAnalysisData): ambas passam por
   * normalizeStream, e o texto é escrito aqui, nunca pelo modelo.
   */
  public static final String CONSULTATION_NOTICE = """
      > **Leitura para consulta:** estes teores não passaram pela conferência com os índices do laboratório. \
      Para calcular calagem, gessagem ou adubação, envie o laudo pelo talhão e revise a leitura.""";

  private final ChatClient normalizationAgent;

  public SoilAnalysisResultFormatter(@Qualifier("normalizationAgent") ChatClient normalizationAgent) {
    this.normalizationAgent = normalizationAgent;
  }

  public Flux<String> normalizeStream(String rawJson) {
    if (rawJson == null || rawJson.isBlank()) {
      return Flux.error(new AiIntegrationException("Dados brutos não encontrados para normalização"));
    }

    return normalizationAgent.prompt()
        .system(NORMALIZATION_PROMPT)
        .user(rawJson)
        .stream()
        .content()
        // O usuário recebe a frase fixa; a falha de verdade (cota, 5xx, tempo esgotado) fica aqui, no log.
        .doOnError(
            e -> !(e instanceof AiIntegrationException),
            e -> log.error("Falha do modelo ao organizar os dados do laudo", e))
        .onErrorMap(
            e -> !(e instanceof AiIntegrationException),
            e -> new AiIntegrationException("Falha ao organizar os dados do laudo. Tente novamente em instantes.", e))
        .concatWith(Flux.just("\n\n" + CONSULTATION_NOTICE));
  }
}
