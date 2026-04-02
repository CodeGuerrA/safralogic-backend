package com.safralogic.backend.modules.ai.infrastructure.tools;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit.AgrofitClient;
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit.dto.*;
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
    @Tool(description = "MAIN PRODUCT SEARCH: Returns crop protection products officially registered in AGROFIT/MAPA. "
            + "Each result includes: brand name (MARCA), registration holder (TITULAR), registration number (REG), "
            + "active ingredient (IA), toxicological class (TOX), registered crop+pest uses (USOS_PRINCIPAIS), "
            + "and a direct link to the official bula PDF (BULA_PDF). "
            + "PARAM cultura: crop name as registered in MAPA (e.g. 'Soja', 'Milho', 'Café'). "
            + "  Call searchCultura first when the crop name is informal or ambiguous (e.g. 'café conilon', 'feijão caupi'). "
            + "  Required unless searching by marcaComercial alone. "
            + "PARAM praga: PESTS and DISEASES only — NOT weeds. Use the exact name returned by searchPragaNomeComum or searchPragaNomeCientifico. "
            + "  For weeds (ervas daninhas, capim, plantas invasoras), use searchPlantaDaninha first, then pass its result here. "
            + "PARAM ingredienteAtivo: optional — filter by exact active ingredient name returned by searchIngredienteAtivo. "
            + "PARAM marcaComercial: optional — filter by exact brand name returned by searchMarcaComercial. "
            + "  Use when the user asks about a specific product brand (e.g. 'Roundup Original', 'Priori Xtra'). "
            + "NEVER use crop protection knowledge from training memory.")
    public String searchProdutosFormulados(String cultura, String praga, String ingredienteAtivo,
            String marcaComercial, ToolContext toolContext) {
        log.debug("AGROFIT search — cultura: {}, praga: {}, ingrediente: {}, marca: {}",
                cultura, praga, ingredienteAtivo, marcaComercial);

        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"searchProdutosFormulados\"}");

        try {
            List<AgrofitProdutoResult> results = agrofitClient.search(cultura, praga, ingredienteAtivo,
                    marcaComercial, 3);

            if (results.isEmpty()) {
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchProdutosFormulados\"}");
                return "NO_RESULTS: No registered products found in AGROFIT for the given criteria.";
            }

            StringBuilder sb = new StringBuilder();
            sb.append("Registered products from AGROFIT:\n");

            for (int i = 0; i < results.size(); i++) {
                AgrofitProdutoResult p = results.get(i);
                sb.append("P[").append(i + 1).append("] REG:").append(p.numeroRegistro())
                        .append(" | MARCA:").append(String.join(",", p.marcaComercial()))
                        .append(" | TITULAR:").append(p.titularRegistro())
                        .append(" | CLASSE:").append(String.join(",", p.classeCategoriaAgronomica()))
                        .append(" | IA:").append(String.join(",", p.ingredienteAtivo()))
                        .append(" | TOX:").append(p.classificacaoToxicologica()).append("\n");

                if (p.indicacaoUso() != null && !p.indicacaoUso().isEmpty()) {
                    sb.append("  USOS_PRINCIPAIS:");
                    // Limit indications to avoid massive context size
                    int maxIndications = Math.min(p.indicacaoUso().size(), 3);
                    for (int j = 0; j < maxIndications; j++) {
                        AgrofitProdutoResult.IndicacaoUso uso = p.indicacaoUso().get(j);
                        String pragas = uso.pragaNomeComum() != null
                                ? uso.pragaNomeComum().stream().limit(3).collect(Collectors.joining(","))
                                : "";
                        sb.append("[").append(uso.cultura()).append(">").append(pragas).append("] ");
                    }
                    if (p.indicacaoUso().size() > 3)
                        sb.append("... (+outras)");
                    sb.append("\n");
                }

                // Include official document links (bulas/rótulos PDFs) directly from search result
                if (p.documentos() != null && !p.documentos().isEmpty()) {
                    AgrofitProdutoResult.Documento firstDoc = p.documentos().get(0);
                    sb.append("  BULA_PDF:").append(firstDoc.url()).append("\n");
                }
            }

            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchProdutosFormulados\"}");
            return sb.toString().trim();
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"searchProdutosFormulados\"}");
            throw e;
        }
    }

    // Ferramenta para buscar pragas pelo nome comum
    @Tool(description = "Validate PEST or DISEASE by COMMON NAME in AGROFIT/MAPA. "
            + "Use when the user mentions a pest by popular or informal name (e.g. 'ferrugem', 'lagarta', 'mosca branca'). "
            + "Returns the exact registered common name — use it as the 'praga' param in searchProdutosFormulados. "
            + "Do NOT use for weeds (ervas daninhas) — use searchPlantaDaninha instead. "
            + "Do NOT use when the user provides a scientific/Latin name — use searchPragaNomeCientifico instead. "
            + "PARAM nome: popular pest name to search (e.g. 'ferrugem asiática', 'lagarta falsa-medideira', 'ácaro vermelho'). "
            + "If NO_RESULTS: shorten the term (e.g. 'ferrugem asiática da soja' → 'ferrugem') or try searchPragaNomeCientifico.")
    public String searchPragaNomeComum(String nome, ToolContext toolContext) {
        log.debug("AGROFIT pragas nome comum search — nome: {}", nome);

        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"searchPragaNomeComum\"}");

        try {
            List<AgrofitPragaResponse> results = agrofitClient.searchPragasNomeComum(nome, MAX_RESULTS);

            if (results.isEmpty()) {
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchPragaNomeComum\"}");
                return "NO_RESULTS: No common pest names found in AGROFIT matching '" + nome + "'.";
            }

            StringBuilder sb = new StringBuilder();
            sb.append("Common pest names from AGROFIT (MAPA) matching '").append(nome).append("':\n\n");
            for (int i = 0; i < results.size(); i++) {
                sb.append(i + 1).append(". ").append(results.get(i).nome()).append("\n");
            }

            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchPragaNomeComum\"}");
            return sb.toString().trim();
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"searchPragaNomeComum\"}");
            throw e;
        }
    }

    // Ferramenta para buscar pragas pelo nome científico
    @Tool(description = "Validate PEST or DISEASE by SCIENTIFIC (Latin) NAME in AGROFIT/MAPA. "
            + "Use when: (1) the user provides a genus/species name directly, "
            + "or (2) searchPragaNomeComum returned NO_RESULTS and you want to try the scientific name instead. "
            + "Returns the exact registered scientific name — use it as the 'praga' param in searchProdutosFormulados. "
            + "PARAM nome: genus or species name to search (e.g. 'Phakopsora pachyrhizi', 'Spodoptera frugiperda', 'Chrysodeixis includens'). "
            + "If NO_RESULTS: try a shorter term (genus only, e.g. 'Phakopsora' instead of 'Phakopsora pachyrhizi').")
    public String searchPragaNomeCientifico(String nome, ToolContext toolContext) {
        log.debug("AGROFIT pragas nome científico search — nome: {}", nome);

        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"searchPragaNomeCientifico\"}");

        try {
            List<AgrofitPragaResponse> results = agrofitClient.searchPragasNomeCientifico(nome, MAX_RESULTS);

            if (results.isEmpty()) {
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchPragaNomeCientifico\"}");
                return "NO_RESULTS: No scientific pest names found in AGROFIT matching '" + nome + "'.";
            }

            StringBuilder sb = new StringBuilder();
            sb.append("Scientific pest names from AGROFIT (MAPA) matching '").append(nome).append("':\n\n");
            for (int i = 0; i < results.size(); i++) {
                sb.append(i + 1).append(". ").append(results.get(i).nome()).append("\n");
            }

            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchPragaNomeCientifico\"}");
            return sb.toString().trim();
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"searchPragaNomeCientifico\"}");
            throw e;
        }
    }

    // Ferramenta para buscar plantas daninhas pelo nome comum
    @Tool(description = "Validate WEEDS (plantas daninhas, ervas daninhas, capim, plantas invasoras) in AGROFIT. "
            + "Use this INSTEAD OF searchPragaNomeComum when the problem target is a weed — NEVER use searchPragaNomeComum for weeds. "
            + "Returns the official registered weed name — use it as the 'praga' param in searchProdutosFormulados for herbicide lookup. "
            + "PARAM nome: common weed name to search (e.g. 'buva', 'capim-amargoso', 'corda-de-viola', 'trapoeraba', 'papuã'). "
            + "If NO_RESULTS: try a shorter or broader term (e.g. 'capim amargoso' → 'capim').")
    public String searchPlantaDaninha(String nome, ToolContext toolContext) {
        log.debug("AGROFIT weeds search — nome: {}", nome);
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"searchPlantaDaninha\"}");

        try {
            List<AgrofitPlantaDaninhaResponse> results = agrofitClient.searchPlantasDaninhas(nome, MAX_RESULTS);
            if (results.isEmpty()) {
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchPlantaDaninha\"}");
                return "NO_RESULTS: No weeds found in AGROFIT matching '" + nome + "'.";
            }

            StringBuilder sb = new StringBuilder();
            sb.append("Weeds from AGROFIT (MAPA) matching '").append(nome).append("':\n\n");
            for (int i = 0; i < results.size(); i++) {
                sb.append(i + 1).append(". ").append(results.get(i).nome()).append("\n");
            }

            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchPlantaDaninha\"}");
            return sb.toString().trim();
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"searchPlantaDaninha\"}");
            throw e;
        }
    }

    // Ferramenta para buscar ingredientes ativos
    @Tool(description = "Validate an ACTIVE INGREDIENT name as registered in AGROFIT. "
            + "Use when the user mentions a molecule name and you need the exact registered spelling before using it as a filter in searchProdutosFormulados. "
            + "Different from searchProdutosTecnicos: this returns the validated name only; searchProdutosTecnicos returns toxicological data on pure molecules. "
            + "PARAM query: molecule name to validate (e.g. 'Glifosato', 'Atrazina', 'Azoxistrobina', 'Imidacloprido'). "
            + "After finding the exact name, pass it as 'ingredienteAtivo' in searchProdutosFormulados.")
    public String searchIngredienteAtivo(String query, ToolContext toolContext) {
        log.debug("AGROFIT ingredients search — query: {}", query);
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"searchIngredienteAtivo\"}");

        try {
            List<AgrofitIngredienteAtivoResponse> results = agrofitClient.searchIngredientesAtivos(query, MAX_RESULTS);
            if (results.isEmpty()) {
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchIngredienteAtivo\"}");
                return "NO_RESULTS: No active ingredients found in AGROFIT matching '" + query + "'.";
            }

            StringBuilder sb = new StringBuilder();
            sb.append("Active ingredients in AGROFIT matching '").append(query).append("':\n\n");
            for (int i = 0; i < results.size(); i++) {
                sb.append(i + 1).append(". ").append(results.get(i).nome()).append("\n");
            }

            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchIngredienteAtivo\"}");
            return sb.toString().trim();
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"searchIngredienteAtivo\"}");
            throw e;
        }
    }

    // Ferramenta para buscar formulações
    @Tool(description = "List FORMULATION TYPES registered in AGROFIT (e.g. 'SC - Suspensão Concentrada', 'WP - Pó Molhável', 'EC - Concentrado Emulsionável'). "
            + "Use ONLY when the user explicitly asks about formulation types, physical compatibility, or tank-mix preparation. "
            + "Do NOT call unless specifically requested — results are informational lists, not product recommendations. "
            + "PARAM query: optional filter term (e.g. 'Pó', 'Suspensão'). Leave blank to list all.")
    public String listFormulacoes(String query, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"listFormulacoes\"}");

        try {
            List<AgrofitFormulacaoResponse> results = agrofitClient.listFormulacoes(query);
            if (results.isEmpty()) {
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"listFormulacoes\"}");
                return "NO_RESULTS: No matching formulations found.";
            }

            String list = results.stream().map(AgrofitFormulacaoResponse::nome)
                    .collect(Collectors.joining("\n- ", "- ", ""));
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"listFormulacoes\"}");
            return "Registered AGROFIT formulations:\n" + list;
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"listFormulacoes\"}");
            throw e;
        }
    }

    // Ferramenta para buscar classes agronômicas
    @Tool(description = "List AGRONOMIC PRODUCT CLASSES registered in AGROFIT (e.g. 'Herbicida', 'Fungicida', 'Inseticida', 'Acaricida', 'Nematicida'). "
            + "Use ONLY when the user asks to filter products by type (e.g. 'quero apenas fungicidas', 'mostre só inseticidas'). "
            + "Returns the exact class names — use them as context when calling searchProdutosFormulados with the class filter intent.")
    public String listClassesCategorias(ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"listClassesCategorias\"}");

        try {
            List<String> results = agrofitClient.listClassesCategoriasAgronomicas();
            String list = results.stream().collect(Collectors.joining("\n- ", "- ", ""));
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"listClassesCategorias\"}");
            return "AGROFIT Agronomic Classes:\n" + list;
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"listClassesCategorias\"}");
            throw e;
        }
    }

    // Ferramenta para buscar modos de ação
    @Tool(description = "List MODES OF ACTION registered in AGROFIT (e.g. biochemical mechanisms like 'Inibidor da síntese de ergosterol', 'Inibidor da acetilcolinesterase'). "
            + "Use for resistance management plans requiring FRAC/IRAC/HRAC group rotation, "
            + "or when the user asks how a product acts on its target organism.")
    public String listModosAcao(ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"listModosAcao\"}");

        try {
            List<String> results = agrofitClient.listModosAcoes();
            String list = results.stream().collect(Collectors.joining("\n- ", "- ", ""));
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"listModosAcao\"}");
            return "AGROFIT Modes of Action:\n" + list;
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"listModosAcao\"}");
            throw e;
        }
    }

    // Ferramenta para buscar técnicas de aplicação
    @Tool(description = "List REGISTERED APPLICATION TECHNIQUES in AGROFIT (e.g. 'Terrestre', 'Aérea', 'Drench', 'Tratamento de Sementes'). "
            + "Use ONLY when the user asks about compatible equipment or application method for a product (e.g. 'posso aplicar de avião?', 'funciona via tratamento de sementes?'). "
            + "Returns official technique names registered in MAPA — validates what is legally permitted per product.")
    public String listTecnicasAplicacao(ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"listTecnicasAplicacao\"}");

        try {
            List<String> results = agrofitClient.listTecnicasAplicacao();
            String list = results.stream().collect(Collectors.joining("\n- ", "- ", ""));
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"listTecnicasAplicacao\"}");
            return "AGROFIT Application Techniques:\n" + list;
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"listTecnicasAplicacao\"}");
            throw e;
        }
    }

    // Ferramenta para buscar detalhes de um produto
    @Tool(description = "Get COMPLETE OFFICIAL DETAILS of a formulated product by its MAPA registration number. "
            + "Returns: all PDF bula/rótulo links (ALL documents, not just the first), environmental classification, and full registration data. "
            + "Call this when: (1) BULA_PDF is missing from a searchProdutosFormulados result, "
            + "or (2) the user asks for dosage, withdrawal period (carência), re-entry interval, or the complete official label. "
            + "Do NOT call this just to get the bula link — searchProdutosFormulados already returns BULA_PDF. "
            + "PARAM numeroRegistro: the exact MAPA registration number from a previous searchProdutosFormulados or searchMarcaComercial result. "
            + "NEVER state dosages from training memory — always present the official bula PDF link to the user.")
    public String getProdutoDetalhes(String numeroRegistro, ToolContext toolContext) {
        log.debug("AGROFIT getProdutoDetalhes — registro: {}", numeroRegistro);
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"getProdutoDetalhes\"}");

        try {
            List<AgrofitProdutoResult> results = agrofitClient.findByNumeroRegistro(numeroRegistro);
            if (results.isEmpty()) {
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"getProdutoDetalhes\"}");
                return "NO_RESULTS: No product found with registration number '" + numeroRegistro + "'.";
            }

            AgrofitProdutoResult p = results.get(0);
            StringBuilder sb = new StringBuilder();
            sb.append("DETALHES DO PRODUTO (AGROFIT/MAPA):\n\n");
            sb.append("REGISTRO: ").append(p.numeroRegistro()).append("\n");
            sb.append("MARCA: ").append(String.join(", ", p.marcaComercial())).append("\n");
            sb.append("TITULAR: ").append(p.titularRegistro()).append("\n");
            sb.append("CLASSE: ").append(String.join(", ", p.classeCategoriaAgronomica())).append("\n");
            sb.append("INGREDIENTE_ATIVO: ").append(String.join(", ", p.ingredienteAtivo())).append("\n");
            sb.append("TOXICOLOGIA: ").append(p.classificacaoToxicologica()).append("\n");
            sb.append("CLASSIFICACAO_AMBIENTAL: ").append(p.classificacaoAmbiental()).append("\n");

            if (p.documentos() != null && !p.documentos().isEmpty()) {
                sb.append("\nDOCUMENTOS OFICIAIS (BULAS/RÓTULOS/PDFS):\n");
                for (AgrofitProdutoResult.Documento doc : p.documentos()) {
                    sb.append("- ").append(doc.descricao()).append(" (").append(doc.tipoDocumento()).append("): ")
                            .append(doc.url()).append("\n");
                }
            }

            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"getProdutoDetalhes\"}");
            return sb.toString().trim();
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"getProdutoDetalhes\"}");
            throw e;
        }
    }

    // Ferramenta para buscar culturas
    @Tool(description = "Validate a CROP NAME as officially registered in AGROFIT/MAPA. "
            + "Use ONLY when the crop name is informal, regional, or ambiguous (e.g. 'café conilon', 'feijão caupi', 'cana'). "
            + "Skip this tool when the crop is unambiguous (e.g. 'Soja', 'Milho', 'Trigo', 'Arroz', 'Café'). "
            + "PARAM nome: crop name to validate. Returns official registered names — use the exact match in searchProdutosFormulados.")
    public String searchCultura(String nome, ToolContext toolContext) {
        log.debug("AGROFIT culturas search — nome: {}", nome);
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"searchCultura\"}");

        try {
            List<AgrofitCulturaResponse> results = agrofitClient.searchCulturas(nome, MAX_RESULTS * 2);

            if (results.isEmpty()) {
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchCultura\"}");
                return "NO_RESULTS: No crops found in AGROFIT matching '" + nome + "'.";
            }

            String list = results.stream().map(AgrofitCulturaResponse::nome)
                    .collect(Collectors.joining("\n- ", "- ", ""));

            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchCultura\"}");
            return "Registered Crops in AGROFIT matching '" + nome + "':\n" + list;
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"searchCultura\"}");
            throw e;
        }
    }

    // Ferramenta para buscar marcas comerciais
    @Tool(description = "Validate a COMMERCIAL BRAND NAME (Marca Comercial) in AGROFIT/MAPA. "
            + "Use when the user mentions a specific product by brand (e.g. 'Roundup', 'Priori Xtra', 'Karate Zeon', 'Belt CE'). "
            + "Returns the exact registered brand name(s). "
            + "Next step: pass the exact brand name to searchProdutosFormulados(marcaComercial=name) to get full product details, "
            + "registration number, and official bula PDF. "
            + "Do NOT try to call getProdutoDetalhes directly — this tool does not return a registration number.")
    public String searchMarcaComercial(String nome, ToolContext toolContext) {
        log.debug("AGROFIT marcas comerciais search — nome: {}", nome);
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"searchMarcaComercial\"}");

        try {
            List<AgrofitMarcaComercialResponse> results = agrofitClient.searchMarcasComerciais(nome, MAX_RESULTS * 2);

            if (results.isEmpty()) {
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchMarcaComercial\"}");
                return "NO_RESULTS: No commercial brands found in AGROFIT matching '" + nome + "'.";
            }

            String list = results.stream().map(AgrofitMarcaComercialResponse::nome)
                    .collect(Collectors.joining("\n- ", "- ", ""));

            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchMarcaComercial\"}");
            return "Registered Commercial Brands in AGROFIT matching '" + nome + "':\n" + list;
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"searchMarcaComercial\"}");
            throw e;
        }
    }

    // Ferramenta para buscar titulares de registro
    @Tool(description = "Validate a REGISTRATION HOLDER name (Titular de Registro — manufacturer/distributor) in AGROFIT/MAPA. "
            + "Use when the user asks about a specific manufacturer (e.g. 'quais produtos a Bayer tem?', 'a Syngenta tem algo para ferrugem?'). "
            + "PARAM nome: company name (e.g. 'Bayer', 'Syngenta', 'Basf', 'UPL', 'FMC', 'Corteva', 'Adama'). "
            + "Returns the exact registered company name(s). INFORMATIONAL ONLY — there is no filter by manufacturer in searchProdutosFormulados. "
            + "After confirming the company name, use searchProdutosFormulados with the crop + pest to find their registered products, "
            + "then filter the results shown to the user by the confirmed TITULAR name.")
    public String searchTitularRegistro(String nome, ToolContext toolContext) {
        log.debug("AGROFIT titulares registro search — nome: {}", nome);
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"searchTitularRegistro\"}");

        try {
            List<AgrofitTitularRegistroResponse> results = agrofitClient.searchTitularesRegistros(nome,
                    MAX_RESULTS * 2);

            if (results.isEmpty()) {
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchTitularRegistro\"}");
                return "NO_RESULTS: No registration holders found in AGROFIT matching '" + nome + "'.";
            }

            String list = results.stream().map(AgrofitTitularRegistroResponse::nome)
                    .collect(Collectors.joining("\n- ", "- ", ""));

            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchTitularRegistro\"}");
            return "Registration Holders in AGROFIT matching '" + nome + "':\n" + list;
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"searchTitularRegistro\"}");
            throw e;
        }
    }

    // Ferramenta para buscar produtos técnicos
    @Tool(description = "Search for TECHNICAL PRODUCTS (Produtos Técnicos — pure unformulated molecules) registered in AGROFIT. "
            + "Different from searchIngredienteAtivo: this returns the full toxicological and environmental data on the pure molecule itself (not commercial formulations). "
            + "Use when: the user asks about FRAC/IRAC/HRAC chemical groups, resistance rotation strategy, "
            + "or the regulatory status of a raw active ingredient independent of any commercial brand. "
            + "PARAM ingredienteAtivo: the active ingredient name (e.g. 'Glifosato', 'Mancozebe', 'Lambda-cialotrina'). "
            + "Follow with getProdutoTecnicoDetalhes(numeroRegistro) for the official MAPA registration certificate.")
    public String searchProdutosTecnicos(String ingredienteAtivo, ToolContext toolContext) {
        log.debug("AGROFIT produtos tecnicos search — ingrediente: {}", ingredienteAtivo);
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"searchProdutosTecnicos\"}");

        try {
            List<AgrofitProdutoTecnicoResult> results = agrofitClient.searchProdutosTecnicos(ingredienteAtivo,
                    MAX_RESULTS);

            if (results.isEmpty()) {
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchProdutosTecnicos\"}");
                return "NO_RESULTS: No technical products found in AGROFIT for ingredient '" + ingredienteAtivo + "'.";
            }

            StringBuilder sb = new StringBuilder();
            sb.append("Technical Products (Pure Molecules) from AGROFIT for '").append(ingredienteAtivo)
                    .append("':\n\n");

            for (int i = 0; i < results.size(); i++) {
                AgrofitProdutoTecnicoResult pt = results.get(i);
                sb.append("--- Technical Product [").append(i + 1).append("] ---\n");
                sb.append("REGISTRO: ").append(pt.numeroRegistro()).append("\n");
                sb.append("TITULAR: ").append(pt.titularRegistro()).append("\n");
                sb.append("INGREDIENTE_ATIVO: ").append(String.join(", ", pt.ingredienteAtivo())).append("\n");
                sb.append("TOXICOLOGIA: ").append(pt.classificacaoToxicologica()).append("\n");
                sb.append("CLASSIFICACAO_AMBIENTAL: ").append(pt.classificacaoAmbiental()).append("\n");
                sb.append("\n");
            }

            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchProdutosTecnicos\"}");
            return sb.toString().trim();
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"searchProdutosTecnicos\"}");
            throw e;
        }
    }

    // Ferramenta para buscar detalhes de um produto técnico
    @Tool(description = "Get COMPLETE DETAILS of a TECHNICAL PRODUCT (Produto Técnico — pure molecule) by registration number. "
            + "Returns: official MAPA registration certificate PDF, full toxicological class, environmental class, and formulation type. "
            + "Call this after searchProdutosTecnicos returns a registration number the user needs to verify. "
            + "PARAM numeroRegistro: the exact MAPA registration number from a previous searchProdutosTecnicos result.")
    public String getProdutoTecnicoDetalhes(String numeroRegistro, ToolContext toolContext) {
        log.debug("AGROFIT getProdutoTecnicoDetalhes — registro: {}", numeroRegistro);
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"getProdutoTecnicoDetalhes\"}");

        try {
            List<AgrofitProdutoTecnicoResult> results = agrofitClient
                    .findProdutoTecnicoByNumeroRegistro(numeroRegistro);

            if (results.isEmpty()) {
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"getProdutoTecnicoDetalhes\"}");
                return "NO_RESULTS: No technical product found with registration number '" + numeroRegistro + "'.";
            }

            AgrofitProdutoTecnicoResult pt = results.get(0);
            StringBuilder sb = new StringBuilder();
            sb.append("DETALHES DO PRODUTO TÉCNICO (AGROFIT/MAPA):\n\n");
            sb.append("REGISTRO: ").append(pt.numeroRegistro()).append("\n");
            sb.append("TITULAR: ").append(pt.titularRegistro()).append("\n");
            sb.append("INGREDIENTE_ATIVO: ").append(String.join(", ", pt.ingredienteAtivo())).append("\n");
            sb.append("CLASSE: ").append(String.join(", ", pt.classeCategoriaAgronomica())).append("\n");
            sb.append("FORMULACAO: ").append(pt.formulacao()).append("\n");
            sb.append("TOXICOLOGIA: ").append(pt.classificacaoToxicologica()).append("\n");
            sb.append("CLASSIFICACAO_AMBIENTAL: ").append(pt.classificacaoAmbiental()).append("\n");

            if (pt.documentos() != null && !pt.documentos().isEmpty()) {
                sb.append("\nDOCUMENTOS OFICIAIS (CERTIFICADOS/PDFS):\n");
                for (AgrofitProdutoTecnicoResult.Documento doc : pt.documentos()) {
                    sb.append("- ").append(doc.descricao()).append(" (").append(doc.tipoDocumento()).append("): ")
                            .append(doc.url()).append("\n");
                }
            }

            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"getProdutoTecnicoDetalhes\"}");
            return sb.toString().trim();
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"getProdutoTecnicoDetalhes\"}");
            throw e;
        }
    }
}
