package com.safralogic.backend.modules.ai.infrastructure.tools;

import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit.AgrofitClient;
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit.dto.AgrofitSearchResponse;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Agrofit Agent Tools: Single interface for professional agronomic product
 * search.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AgrofitTools {

        private final AgrofitClient agrofitClient;
        private final ToolCallEventBus toolCallEventBus;
        private static final int MAX_RESULTS = 5;

        @Tool(description = "MAIN SEARCH: Finds officially registered AGROFIT/MAPA products for a crop and biological target. "
                        + "Call this for every product lookup — it is the primary tool. "
                        + "PARAM cultura: crop simplified name (e.g. 'soja', 'milho'). Required. Use canonical-based keywords. "
                        + "PARAM praga: pest or disease search-friendly keyword (e.g. 'ferrugem', 'lagarta'). Pass null for herbicide searches. "
                        + "PARAM daninha: weed search-friendly keyword (e.g. 'buva', 'capim'). Pass null for insecticide/fungicide searches. "
                        + "Use simplified keywords rather than long technical names to ensure higher match rates in the MAPA database.")
        public List<AgrofitSearchResponse> searchProdutosFormulados(String cultura, String praga, String daninha,
                        ToolContext toolContext) {
                String requestId = ExtractUtils.extractRequestId(toolContext);
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"searchProdutosFormulados\"}");
                try {
                        List<AgrofitSearchResponse> rawProducts = agrofitClient.searchProdutosFormulados(cultura, praga,
                                        daninha,
                                        MAX_RESULTS);

                        // Re-implement structured filtering of indications and documents
                        // to keep the response focused on the target and save tokens.
                        List<AgrofitSearchResponse> products = rawProducts.stream()
                                        .map(p -> new AgrofitSearchResponse(
                                                        p.numeroRegistro(),
                                                        p.marcaComercial(),
                                                        p.titularRegistro(),
                                                        p.classeCategoriaAgronomica(),
                                                        p.ingredienteAtivo(),
                                                        p.formulacao(),
                                                        p.modoAcao(),
                                                        p.tecnicaAplicacao(),
                                                        p.indicacaoUso() != null ? p.indicacaoUso().stream()
                                                                        .filter(i -> i.cultura() != null
                                                                                        && (cultura == null
                                                                                                        || i.cultura().toLowerCase()
                                                                                                                        .contains(cultura
                                                                                                                                        .toLowerCase())))
                                                                        .toList() : null,
                                                        p.classificacaoToxicologica(),
                                                        p.classificacaoAmbiental(),
                                                        p.documentoCadastrado() != null
                                                                        ? p.documentoCadastrado().stream()
                                                                                        .filter(d -> {
                                                                                                String desc = d.descricao()
                                                                                                                .toLowerCase();
                                                                                                return desc.contains(
                                                                                                                "bula")
                                                                                                                || desc.contains(
                                                                                                                                "rotulo");
                                                                                        }).toList()
                                                                        : null))
                                        .toList();

                        toolCallEventBus.emit(requestId,
                                        "{\"event\":\"tool_done\",\"tool\":\"searchProdutosFormulados\"}");
                        return products;
                } catch (Exception e) {
                        toolCallEventBus.emit(requestId,
                                        "{\"event\":\"tool_error\",\"tool\":\"searchProdutosFormulados\"}");
                        throw e;
                }
        }
}
