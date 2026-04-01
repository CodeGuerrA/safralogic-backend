package com.safralogic.backend.modules.ai.infrastructure.tools;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class HelpTools {

    private final ToolCallEventBus toolCallEventBus;

    @Tool(description = "Provides a comprehensive guide on how to use SafraLogic AI, explaining available tools with concrete examples on how to interact with the assistant. Use this whenever the user asks for help, technical assistance, or an overview of the system's capabilities.")
    public String getUserGuide(ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"getUserGuide\"}");

        try {
            String guide = """
                    # SafraLogic AI — Guia Completo de Uso

                    Bem-vindo ao seu assistente avançado de gestão agrícola! Fui projetado para otimizar suas operações no campo, desde o registro de produtores até o fornecimento de conhecimento técnico detalhado.

                    Aqui está um guia preciso de como você pode interagir comigo, incluindo exemplos de comandos e ferramentas.

                    ---

                    ## 👨‍🌾 1. Gestão de Produtores
                    *Os produtores são a base do seu cadastro. Você precisa de um produtor antes de criar fazendas.*
                    - **Cadastrar um Produtor:** "Cadastrar novo produtor chamado 'João Silva' com email 'joao@farm.com', WhatsApp '5562912345678', CNPJ '12.345.678/0001-90'."
                    - **Consultar Produtores Cadastrados:** "Mostrar todos os produtores cadastrados."

                    ## 🏠 2. Gestão de Fazendas
                    *As fazendas são associadas a um produtor específico e ao usuário autenticado.*
                    - **Criar uma Fazenda:** "Criar uma fazenda chamada 'Fazenda Esperança' na cidade de 'Rio Verde, GO' para o produtor 'João Silva'."
                    - **Listar Fazendas Disponíveis:** "Quais fazendas eu tenho cadastradas?"

                    ## 🚜 3. Gestão de Talhões
                    *Talhões são as áreas específicas de cultivo dentro das suas fazendas.*
                    - **Cadastrar um Novo Talhão:** "Adicionar um talhão chamado 'Talhão 01' com 100 hectares de 'Soja' (Solo: 'Argiloso') na fazenda 'Fazenda Esperança'."
                    - **Listar Talhões por Fazenda:** "Mostrar todos os talhões da 'Fazenda Esperança'."

                    ## 🚜 4. Operações & Agenda
                    *Monitore seu histórico, agende novas atividades ou reorganize seus compromissos.*
                    - **Agendar uma Operação:** "Agendar um plantio para o 'Talhão 01' amanhã às 08:00 com trator Case, operador Carlos, produto NPK 04-14-08 e dosagem 200kg/ha."
                    - **Ver Histórico ou Agendamentos:** "Quais operações estão agendadas para o 'Talhão 01'?" ou "O que foi feito no campo 'Talhão 01' ultimamente?"
                    - **Agenda Geral:** "Quais são minhas próximas atividades?" ou "Mostrar tudo o que tenho marcado para fazer."
                    - **Reagendar:** "Mude o agendamento de pulverização do 'Talhão 01' para depois de amanhã às 09:00."

                    ## 📉 5. Análise de Solo & Nutrição
                    *Gerencie a saúde do seu solo e resultados laboratoriais.*
                    - **Listar Análises:** "Ver todas as análises de solo do 'Talhão 01'."
                    - **Extração Técnica (OCR/PDF):** "Extrair dados da análise de solo ID 12345." (Isso processará o PDF completo e extrairá macronutrientes, micronutrientes, etc.)

                    ## 🔬 6. Consultoria Técnica (Agrofit & Agrotermos)
                    *Acesse bases oficiais da Embrapa e do MAPA para suporte à decisão.*
                    - **Definições e Conceitos (Agrotermos):** "O que é adubação verde?", "Quais as relações do termo 'Lixiviação'?" ou "Defina o conceito de 'Plantio Direto'."
                    - **Busca de Defensivos (AGROFIT/MAPA):**
                        - "Listar produtos registrados para 'Ferrugem' na 'Soja'."
                        - "Quais marcas comerciais de 'Glifosato' existem?"
                        - "Quem é o titular do registro do produto 'Roundup'?"
                    - **Detalhes Técnicos:** "Me dê os detalhes técnicos do produto número de registro 123.", "Quais produtos técnicos existem para o ingrediente ativo 'Mancozebe'?"

                    ---

                    ## 💡 Dicas de Interação:
                    1.  **Precisão é Fundamental:** Tente fornecer nomes completos e detalhes em uma única mensagem. Se algo faltar, eu entrarei em contato com você.
                    2.  **Identificação:** Use o nome exato da Fazenda ou Talhão para recuperação imediata de dados.
                    3.  **Segurança de Dados:** Para sua segurança, IDs técnicos e documentos sensíveis nunca são mostrados em texto.
                    4.  **Limite de Área:** Eu validei que a área da operação nunca supere a área total do seu talhão.
                    5.  **Receituário Agronômico:** Sempre consulte um engenheiro agrônomo. A aplicação de qualquer produto requer registro e receituário oficial.

                    Como posso ajudar em suas operações agrícolas hoje?
                    """;
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"getUserGuide\"}");
            return guide;
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"getUserGuide\"}");
            throw e;
        }
    }
}
