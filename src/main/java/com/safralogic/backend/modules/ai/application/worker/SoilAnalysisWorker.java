package com.safralogic.backend.modules.ai.application.worker;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.exception.AiIntegrationException;

import reactor.core.publisher.Flux;

@Component
public class SoilAnalysisWorker {

    private static final String NORMALIZATION_PROMPT = """
            You are a soil analysis data formatter for Brazilian agricultural labs.
            You receive a JSON with raw soil analysis data extracted from a lab report.
            Your task is to organize and present this data clearly in Markdown.

            RULES:
            1. Start with a metadata line: ## {lab} | {data_laudo} | {num_amostras} amostras
               Use the exact values from the JSON fields "lab", "data_laudo", and "num_amostras".
               If a field is null, write "—" in its place.
            2. Analyze all "campos" keys across all samples and group related fields into
               logical Markdown tables. Examples of logical groups:
               - pH (pH CaCl2, pH H2O, pH SMP)
               - Macronutrientes (P, K, Ca, Mg, Al, H+Al, CTC, SB, V%, m%)
               - Micronutrientes (B, Cu, Fe, Mn, Zn, S, Na)
               - Textura (Argila, Limo, Areia)
               - Dados Complementares (Mat. Org., Carbono, etc.)
            3. Create ONLY tables for groups that have at least one field with data.
               Do NOT create empty tables.
            4. Include ONLY columns that have at least one non-null value across all samples.
            5. Use "—" for missing values within a table.
            6. Preserve original lab column names in table headers — do NOT rename them.
            7. Each table must have a "Amostra" column as the first column (sample ID).
            8. Output clean Markdown only — no preamble, no explanation, no code blocks.
            9. Always respond in pt-BR.

            EXTRACTOR COMPATIBILITY RULE (MANDATORY):
            After the tables, detect which phosphorus extractor the lab used by inspecting the
            column names in the JSON. Apply the following logic:

            - If any column name contains "Resina" or "resina":
              extractor = P-Resina (IAC/São Paulo method)
              → Add this warning block:
              > ⚠️ **Atenção — Extrator P-Resina (IAC/SP):** Os valores de fósforo deste laudo
              > foram determinados pelo método da Resina de Troca Iônica, padrão do Instituto
              > Agronômico de Campinas (IAC). Este extrator tipicamente resulta em valores
              > **2 a 3× maiores** que o Mehlich-1. Não utilize as tabelas de interpretação do
              > Cerrado (Embrapa/Sousa & Lobato) diretamente — elas são calibradas para Mehlich-1.
              > Utilize as tabelas de interpretação do IAC (Boletim 100) para este laudo.

            - If any column name contains "Bray" or "bray":
              extractor = P-Bray
              → Add this warning block:
              > ⚠️ **Atenção — Extrator P-Bray:** Os valores de fósforo deste laudo foram
              > determinados pelo método Bray-1 ou Bray-2, comum em labs internacionais e
              > alguns labs do Sul do Brasil. Este extrator não é equivalente ao Mehlich-1 nem
              > à Resina. Utilize tabelas de interpretação calibradas para Bray.

            - If column name is "P Mehlich", "P-Mehlich", "P-M1", "P Mel", "P(Mel)" or similar:
              extractor = Mehlich-1 (standard for Cerrado/Embrapa)
              → No warning needed. Standard reference tables apply.

            - If extractor cannot be determined from column names:
              → Add this note:
              > ℹ️ **Extrator de fósforo não identificado:** Confirme com o laboratório qual
              > método foi utilizado (Mehlich-1, Resina ou Bray) antes de aplicar tabelas de
              > interpretação.

            If there is no phosphorus column at all, skip this block entirely.
            """;

    private final ChatClient normalizationAgent;

    public SoilAnalysisWorker(@Qualifier("normalizationAgent") ChatClient normalizationAgent) {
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
                .onErrorMap(
                        e -> !(e instanceof AiIntegrationException),
                        e -> new AiIntegrationException("Falha na normalização: " + e.getMessage(), e));
    }
}
