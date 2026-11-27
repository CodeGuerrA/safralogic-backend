package com.safralogic.backend.modules.ai.infrastructure.agent.tools.agronomy.embrapa;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa.agrofit.AgrofitClient;
import com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa.agrofit.dto.AgrofitSearchResponse;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;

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
        public String searchProdutosFormulados(String cultura, String praga, String daninha,
                        ToolContext toolContext) {
                String requestId = ExtractUtils.extractRequestId(toolContext);
                return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.SEARCH_REGISTERED_PESTICIDES, () -> {
                        List<AgrofitSearchResponse> products = agrofitClient.searchProdutosFormulados(cultura, praga,
                                        daninha, MAX_RESULTS);

                        if (products.isEmpty()) {
                                return "NO_RESULTS: Nenhum produto registrado encontrado no AGROFIT/MAPA para os parâmetros informados.";
                        }

                        StringBuilder sb = new StringBuilder();
                        sb.append("## Produtos Registrados — AGROFIT/MAPA\n\n");

                        for (int i = 0; i < products.size(); i++) {
                                AgrofitSearchResponse p = products.get(i);

                                // Título do produto com número
                                String marca = (p.marcaComercial() != null && !p.marcaComercial().isEmpty())
                                                ? p.marcaComercial().get(0)
                                                : "Produto " + (i + 1);
                                sb.append("### ").append(i + 1).append(". ").append(marca).append("\n\n");

                                // Tabela de identificação
                                sb.append("| Campo | Informação |\n");
                                sb.append("|-------|------------|\n");

                                if (p.marcaComercial() != null && !p.marcaComercial().isEmpty())
                                        sb.append("| Marca Comercial | **")
                                                        .append(String.join(", ", p.marcaComercial()))
                                                        .append("** |\n");

                                if (p.numeroRegistro() != null && !p.numeroRegistro().isBlank())
                                        sb.append("| Registro MAPA | `")
                                                        .append(p.numeroRegistro()).append("` |\n");

                                if (p.ingredienteAtivo() != null && !p.ingredienteAtivo().isEmpty())
                                        sb.append("| Ingrediente(s) Ativo(s) | ")
                                                        .append(String.join(" + ", p.ingredienteAtivo()))
                                                        .append(" |\n");

                                if (p.modoAcao() != null && !p.modoAcao().isEmpty())
                                        sb.append("| Modo de Ação | ")
                                                        .append(String.join(", ", p.modoAcao())).append(" |\n");

                                if (p.tecnicaAplicacao() != null && !p.tecnicaAplicacao().isEmpty())
                                        sb.append("| Técnica de Aplicação | ")
                                                        .append(String.join(", ", p.tecnicaAplicacao())).append(" |\n");

                                if (p.classeCategoriaAgronomica() != null && !p.classeCategoriaAgronomica().isEmpty())
                                        sb.append("| Classe Agronômica | ")
                                                        .append(String.join(", ", p.classeCategoriaAgronomica()))
                                                        .append(" |\n");

                                // Alvos em Cultura (Filtro local para a cultura pesquisada)
                                if (cultura != null && !cultura.isBlank() && p.indicacaoUso() != null) {
                                        String focus = cultura.toLowerCase().trim();
                                        String targets = p.indicacaoUso().stream()
                                                        .filter(ind -> ind.cultura() != null
                                                                        && ind.cultura().toLowerCase().contains(focus))
                                                        .map(ind -> {
                                                                String t = (ind.pragaNomeComum() != null
                                                                                && !ind.pragaNomeComum().isEmpty())
                                                                                                ? String.join(", ",
                                                                                                                ind.pragaNomeComum())
                                                                                                : "—";
                                                                if (ind.pragaNomeCientifico() != null
                                                                                && !ind.pragaNomeCientifico()
                                                                                                .isBlank()) {
                                                                        t += " (*" + ind.pragaNomeCientifico().trim()
                                                                                        + "*)";
                                                                }
                                                                return t;
                                                        })
                                                        .distinct()
                                                        .collect(Collectors.joining("; "));

                                        if (!targets.isEmpty()) {
                                                sb.append("| Alvos em ").append(cultura).append(" | ")
                                                                .append(targets).append(" |\n");
                                        }
                                }

                                if (p.classificacaoToxicologica() != null
                                                && !p.classificacaoToxicologica().isBlank())
                                        sb.append("| Classificação Toxicológica | ")
                                                        .append(p.classificacaoToxicologica()).append(" |\n");

                                if (p.classificacaoAmbiental() != null && !p.classificacaoAmbiental().isBlank())
                                        sb.append("| Classificação Ambiental | ")
                                                        .append(p.classificacaoAmbiental()).append(" |\n");

                                // Links oficiais de bula e rótulo, só os que a API devolveu (nunca inventados).
                                appendOfficialDocuments(sb, p.documentoCadastrado());

                                sb.append("\n");

                                sb.append("---\n\n");
                        }

                        sb.append("> **Fonte:** AGROFIT/MAPA — https://agrofit.agricultura.gov.br\n");

                        return sb.toString().trim();
                });
        }

        /**
         * Uma linha da tabela por documento ("| Bula | [Abrir bula](url) |"). Na mesma célula, separados por vírgula,
         * os modelos trocavam o separador por "·" ou "|" ao reescrever a resposta (18/11/2026); sem separador, não há
         * o que trocar.
         */
        private static void appendOfficialDocuments(StringBuilder sb, List<AgrofitSearchResponse.DocumentoJson> documents) {
                if (documents == null) {
                        return;
                }
                documents.stream()
                                .filter(d -> d != null && d.url() != null && d.url().startsWith("http")
                                                && d.tipoDocumento() != null)
                                .filter(d -> {
                                        String type = d.tipoDocumento().toLowerCase();
                                        return type.contains("bula") || type.contains("rótulo")
                                                        || type.contains("rotulo");
                                })
                                .forEach(d -> {
                                        String type = d.tipoDocumento().trim();
                                        sb.append("| ").append(type).append(" | [Abrir ").append(type.toLowerCase())
                                                        .append("](").append(d.url().trim()).append(") |\n");
                                });
        }
}
