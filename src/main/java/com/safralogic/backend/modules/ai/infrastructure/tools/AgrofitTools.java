package com.safralogic.backend.modules.ai.infrastructure.tools;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit.AgrofitClient;
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit.AgrofitProdutoResult;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class AgrofitTools {

    private static final int MAX_RESULTS = 5;

    private final AgrofitClient agrofitClient;
    private final ToolCallEventBus toolCallEventBus;

    // Ferramenta para meu agente buscar produtos registrados no AGROFIT.
    @Tool(description = "MANDATORY: Official Brazil pesticide registry (AGROFIT/MAPA). "
            + "Use for commercial brands, active ingredients, or toxicological classes. "
            + "PARAM cultura: MANDATORY (e.g. 'Soja', 'Milho'). "
            + "PARAM praga: common name of the pest/disease (e.g. 'ferrugem', 'lagarta do cartucho'). "
            + "PARAM ingredienteAtivo: chemical name (e.g. 'glifosato'). "
            + "Always provide the crop (cultura) to avoid generic results. "
            + "NEVER answer pesticide registration questions from your own knowledge. Always call this tool.")
    public String searchProdutosFormulados(String cultura, String praga, String ingredienteAtivo,
            ToolContext toolContext) {
        log.debug("AGROFIT search — cultura: {}, praga: {}, ingrediente: {}", cultura, praga, ingredienteAtivo);

        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"searchProdutosFormulados\"}");

        try {
            List<AgrofitProdutoResult> results = agrofitClient.search(cultura, praga, ingredienteAtivo, MAX_RESULTS);

            if (results.isEmpty()) {
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchProdutosFormulados\"}");
                return "NO_RESULTS: No registered products found in AGROFIT for the given criteria.";
            }

            StringBuilder sb = new StringBuilder();
            sb.append("Registered products from AGROFIT (MAPA — official Brazil pesticide registry):\n\n");

            for (int i = 0; i < results.size(); i++) {
                AgrofitProdutoResult p = results.get(i);
                sb.append("--- Product [").append(i + 1).append("] ---\n");
                sb.append("REGISTRO: ").append(p.numeroRegistro()).append("\n");
                sb.append("MARCA: ").append(String.join(", ", p.marcaComercial())).append("\n");
                sb.append("TITULAR: ").append(p.titularRegistro()).append("\n");
                sb.append("CLASSE: ").append(String.join(", ", p.classeCategoriaAgronomica())).append("\n");
                sb.append("INGREDIENTE_ATIVO: ").append(String.join(", ", p.ingredienteAtivo())).append("\n");
                sb.append("TOXICOLOGIA: ").append(p.classificacaoToxicologica()).append("\n");
                sb.append("CLASSIFICACAO_AMBIENTAL: ").append(p.classificacaoAmbiental()).append("\n");

                if (p.indicacaoUso() != null && !p.indicacaoUso().isEmpty()) {
                    sb.append("INDICACOES_DE_USO:\n");
                    for (AgrofitProdutoResult.IndicacaoUso uso : p.indicacaoUso()) {
                        String pragas = uso.pragaNomeComum() != null
                                ? uso.pragaNomeComum().stream().collect(Collectors.joining(", "))
                                : "";
                        sb.append("  CULTURA: ").append(uso.cultura()).append(" | PRAGAS: ").append(pragas)
                                .append("\n");
                    }
                }
                sb.append("\n");
            }

            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchProdutosFormulados\"}");
            return sb.toString().trim();
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"searchProdutosFormulados\"}");
            throw e;
        }
    }
}
