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
    @Tool(description = "MANDATORY: Official Brazil pesticide and crop protection product registry (AGROFIT/MAPA). "
            + "Returns officially registered formulated products with brand names, active ingredients, toxicological class, "
            + "environmental class, and registered uses per crop+pest combination. "
            + "PARAM cultura: MANDATORY — the crop name exactly as registered (e.g. 'Soja', 'Milho', 'Café'). "
            + "  Use searchCultura first if the crop name is ambiguous or informal. "
            + "PARAM praga: common name of the pest/disease/weed (e.g. 'ferrugem asiática', 'lagarta do cartucho', 'buva'). "
            + "  Use searchPragaNomeComum first to validate the exact registered name. "
            + "PARAM ingredienteAtivo: optional — filter by active ingredient chemical name (e.g. 'Glifosato', 'Azoxistrobina'). "
            + "Always provide cultura. Use validated pest names from searchPragaNomeComum for best results. "
            + "NEVER answer pesticide questions from your own knowledge. Always call this tool.")
    public String searchProdutosFormulados(String cultura, String praga, String ingredienteAtivo,
            ToolContext toolContext) {
        log.debug("AGROFIT search — cultura: {}, praga: {}, ingrediente: {}", cultura, praga, ingredienteAtivo);

        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"searchProdutosFormulados\"}");

        try {
            List<AgrofitProdutoResult> results = agrofitClient.search(cultura, praga, ingredienteAtivo, 3); // Max 3 to
                                                                                                            // save
                                                                                                            // tokens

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
            }

            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"searchProdutosFormulados\"}");
            return sb.toString().trim();
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"searchProdutosFormulados\"}");
            throw e;
        }
    }

    // Ferramenta para buscar pragas pelo nome comum
    @Tool(description = "MANDATORY FIRST STEP: Search for COMMON NAMES of pests/diseases in AGROFIT/MAPA. "
            + "Always call this BEFORE searchProdutosFormulados when the user mentions a pest by popular/informal name. "
            + "Returns the exact registered common name to use in subsequent product searches. "
            + "PARAM nome: the popular or informal pest name to search (e.g. 'ferrugem', 'lagarta falsa-medideira', 'ácaro vermelho', 'mosca branca'). "
            + "If no result: try searchPragaNomeCientifico or a broader term.")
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
    @Tool(description = "Search for SCIENTIFIC (Latin) NAMES of pests/diseases in AGROFIT/MAPA. "
            + "Use when you need the scientific name for a pest mentioned by the user, or to cross-reference with Agrotermos. "
            + "PARAM nome: genus or species name to search (e.g. 'Phakopsora pachyrhizi', 'Spodoptera frugiperda', 'Chrysodeixis includens', 'Bemisia tabaci'). "
            + "Returns a list of matching scientific names registered in AGROFIT.")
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
    @Tool(description = "Search for WEEDS (plantas daninhas) registered in AGROFIT. "
            + "Use this INSTEAD OF searchPragaNomeComum when the problem is a weed (erva daninha, planta invasora). "
            + "Returns the official AGROFIT registered weed name to use in searchProdutosFormulados for herbicide lookup. "
            + "PARAM nome: common name of the weed (e.g. 'buva', 'capim-amargoso', 'corda-de-viola', 'trapoeraba'). "
            + "If no result, try a shorter or broader term.")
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
    @Tool(description = "Search for ACTIVE INGREDIENTS (ingredientes ativos) registered in AGROFIT. "
            + "Use when the user asks about a specific chemical molecule, or when building a resistance-rotation plan. "
            + "Returns the official registered name and group information for the active ingredient. "
            + "PARAM query: chemical or common name of the active ingredient (e.g. 'Glifosato', 'Atrazina', 'Azoxistrobina', 'Imidacloprido'). "
            + "Combine with searchProdutosTecnicos for toxicological and environmental data on the pure molecule.")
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
    @Tool(description = "List registered FORMULATIONS (e.g. 'WP', 'SC') in AGROFIT. "
            + "Helps with physical compatibility and tank mixing advice. "
            + "PARAM query: optional name filter (e.g. 'Pó'). "
            + "Returns matching formulation names.")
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
    @Tool(description = "List AGRONOMIC CLASSES/CATEGORIES (e.g. 'Herbicida', 'Inseticida') in AGROFIT. "
            + "Used to refine product searches.")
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
    @Tool(description = "List MODES OF ACTION (e.g. 'Sistêmico', 'Contato') from AGROFIT. "
            + "Fundamental to explain how a product impacts its target.")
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
    @Tool(description = "List APPLICATION TECHNIQUES (e.g. 'Terrestre', 'Aérea') from AGROFIT. "
            + "Helps validate if the product is suitable for the producer's equipment.")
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
    @Tool(description = "Get COMPLETE DETAILS of a registered formulated product, including links to official bulas/rótulos (PDF labels). "
            + "MANDATORY when the user asks for dosage, withdrawal period, re-entry interval, or the official product leaflet. "
            + "Returns the registration certificate, classification, and direct PDF links to the official MAPA documents. "
            + "PARAM numeroRegistro: the unique MAPA registration number from a previous searchProdutosFormulados call. "
            + "NEVER state dosages from memory — always use this tool to get the official label link.")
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
    @Tool(description = "Search for registered CROP NAMES (Culturas) in AGROFIT. "
            + "Use to verify the exact registered crop name before calling searchProdutosFormulados. "
            + "Necessary when the user provides an informal, regional, or ambiguous crop name. "
            + "PARAM nome: crop name to search (e.g. 'Soja', 'Milho', 'Trigo', 'Café', 'Cana-de-açúcar', 'Arroz'). "
            + "Returns a list of matching official crop names — use the exact result in searchProdutosFormulados.")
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
    @Tool(description = "Search for COMMERCIAL BRANDS (Marcas Comerciais) registered in AGROFIT. "
            + "Use when the user mentions a specific product brand name and wants to verify its registration or find details. "
            + "PARAM nome: brand name to search (e.g. 'Roundup', 'Priori Xtra', 'Karate Zeon', 'Belt'). "
            + "After finding the brand, use searchProdutosFormulados or getProdutoDetalhes for full registration data.")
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
    @Tool(description = "Search for REGISTRATION HOLDERS (Titulares de Registro — manufacturers and distributors) in AGROFIT. "
            + "Use when the user asks which company manufactures or holds the registration of a specific product. "
            + "PARAM nome: company name to search (e.g. 'Bayer', 'Syngenta', 'Basf', 'UPL', 'FMC', 'Corteva'). "
            + "Returns matching company names registered as holders in AGROFIT/MAPA.")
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
    @Tool(description = "Search for TECHNICAL PRODUCTS (Produtos Técnicos — pure, unformulated molecules) in AGROFIT. "
            + "Use for toxicological and environmental classification of the pure active ingredient, "
            + "or when discussing chemical groups for resistance management (FRAC/IRAC/HRAC). "
            + "PARAM ingredienteAtivo: the chemical active ingredient name (e.g. 'Glifosato', 'Mancozebe', 'Lambda-cialotrina'). "
            + "Follow with getProdutoTecnicoDetalhes to get official registration certificates and PDF documents.")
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
    @Tool(description = "Get COMPLETE DETAILS of a TECHNICAL PRODUCT (Produto Técnico) by its registration number. "
            + "Provides links to the official Technical registration certificates and labels. "
            + "PARAM numeroRegistro: the unique MAPA registration number for the Technical Product.")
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
