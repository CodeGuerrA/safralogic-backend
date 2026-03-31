package com.safralogic.backend.modules.ai.infrastructure.tools;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

@Component
public class HelpTools {

    @Tool(description = "Provides a comprehensive guide on how to use SafraLogic AI, explaining available tools with concrete examples on how to interact with the assistant. Use this whenever the user asks for help, technical assistance, or an overview of the system's capabilities.")
    public String getUserGuide() {
        return """
                # SafraLogic AI — Guia Completo de Uso

                Bem-vindo ao seu assistente avançado de gestão agrícola! Fui projetado para otimizar suas operações no campo, desde o registro de produtores até o fornecimento de conhecimento técnico detalhado.

                Aqui está um guia preciso de como você pode interagir comigo, incluindo exemplos de comandos e ferramentas.

                ---

                ## 👨‍🌾 1. Gestão de Produtores
                *Os produtores são a base do seu cadastro. Você precisa de um produtor antes de criar fazendas.*
                - **Cadastrar um Produtor:**
                    - *Comando:* "Cadastrar novo produtor chamado 'João Silva' com email 'joao@farm.com', WhatsApp '5562912345678', CNPJ '12.345.678/0001-90'."
                - **Consultar Produtores Cadastrados:**
                    - *Comando:* "Mostrar todos os produtores cadastrados."

                ## 🏠 2. Gestão de Fazendas
                *As fazendas são associadas a um produtor específico e ao usuário autenticado.*
                - **Criar uma Fazenda:**
                    - *Comando:* "Criar uma fazenda chamada 'Fazenda Esperança' na cidade de 'Rio Verde, GO' para o produtor 'João Silva'."
                - **Listar Fazendas Disponíveis:**
                    - *Comando:* "Quais fazendas eu tenho cadastradas?"

                ## 🚜 3. Gestão de Talhões
                *Talhões são as áreas específicas de cultivo dentro das suas fazendas.*
                - **Cadastrar um Novo Talhão:**
                    - *Comando:* "Adicionar um talhão chamado 'Talhão 01' com 100 hectares de 'Soja' (Solo: 'Argiloso') na fazenda 'Fazenda Esperança'."
                - **Listar Talhões por Fazenda:**
                    - *Comando:* "Mostrar todos os talhões da 'Fazenda Esperança'."

                ## 📈 4. Operações & Análise de Solo
                *Monitore histórico, atividades e resultados nutricionais.*
                - **Ver Histórico de Operações por Talhão:**
                    - *Comando:* "Quais operações estão agendadas para o 'Talhão 01'?" ou "O que foi feito no campo 'Talhão 01' ultimamente?"
                - **Ver Minha Agenda Geral:**
                    - *Comando:* "Quais são minhas próximas atividades?" ou "Mostrar tudo o que tenho marcado para fazer."
                - **Gerenciar Nutrição do Solo:**
                    - **Listar Análises:** "Ver todas as análises de solo do 'Talhão 01'."
                    - **Extração Técnica:** "Extrair dados da análise de solo ID 12345." (Isso processará o PDF completo e extrairá macronutrientes, micronutrientes, etc.)

                ## 🔬 5. Conhecimento Técnico & Registro Oficial (Embrapa/MAPA)
                - **Perguntas Agronômicas (Base Embrapa):**
                    - *Comando:* "Como devo manejar a Ferrugem Asiática na Soja?" ou "Qual a melhor adubação NPK para Milho no Cerrado?"
                - **Registro de Defensivos / Produtos (Base AGROFIT/MAPA):**
                    - *Comando:* "Listar produtos registrados para Mosca-Branca no Tomate." ou "Qual a dosagem legal para 'Glifosato' no Milho?"

                ---

                ## 💡 Dicas de Interação:
                1.  **Precisão é Fundamental:** Tente fornecer nomes completos e detalhes em uma única mensagem. Se algo faltar (como cidade ou tipo de cultura), eu entrarei em contato com você.
                2.  **Identificação:** Use o nome exato da Fazenda ou Talhão para recuperação imediata de dados.
                3.  **PDFs:** Nosso sistema pode processar PDFs de análise de solo. Uma vez carregados, você pode solicitar a extração técnica dos dados para auxiliar na tomada de decisões.

                Como posso ajudar em suas operações agrícolas hoje?
                """;
    }
}
