package com.safralogic.backend.modules.ai.infrastructure.agent.worker.inventory;

import java.util.List;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.session.SessionService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.safralogic.backend.modules.ai.application.worker.core.HelpEntry;
import com.safralogic.backend.modules.ai.application.worker.core.RouteGuide;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;
import com.safralogic.backend.modules.ai.infrastructure.agent.config.ToolsAgentFactory;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.inventory.InventoryTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.inventory.InventoryWriteTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.privacy.DocumentMaskingAdvisor;

/**
 * Tudo o que o especialista de estoque traz para a aplicação, sem tocar no {@code AiConfig}: o agente com as
 * ferramentas dele (duas de leitura e duas que só propõem compra e ajuste, gravadas no Confirmar) e o trecho dele
 * no prompt do roteador.
 */
@Configuration
public class InventoryAgentConfig {

    @Bean
    public RouteGuide inventoryRouteGuide() {
        return new RouteGuide(RouteDecision.INVENTORY,
                """
                - INVENTORY: user asks about the stock of inputs (insumos: seeds, fertilizers, soil correctives, pesticides): how much of an input is left ("quanto tenho de glifosato", "meu estoque", "o que está acabando"), what is below the minimum, or the statement of an input ("extrato do adubo", "o que movimentou o glifosato", "quando comprei sulfato"); also registering a purchase of an input ("comprei 200 litros de glifosato a 38,50") or adjusting the balance after a count ("contei 120 litros de glifosato").
                  BOUNDARIES of INVENTORY:
                  - Spending or buying is not in stock: "quanto gastei no talhão 1" or "deu lucro?" is SEASON_RESULT; "agende a aplicação de glifosato" is OPERATION.
                  - A general question about a product is not stock: "para que serve o glifosato" or "qual fungicida registrado para ferrugem" is SIMPLE_AGRO.""",
                true, List.of("Current Flow INVENTORY_ACTIVE + \"agende a pulverização para amanhã\" -> OPERATION", "Current Flow OPERATION_ACTIVE + \"quanto tenho de glifosato?\" -> INVENTORY"),
                List.of(
                        new HelpEntry("Estoque",
                                "Saldo dos insumos, o que está abaixo do mínimo, o extrato de movimentos de um insumo, "
                                        + "e o registro de uma compra ou de um ajuste de contagem, com Confirmar e Desfazer",
                                "Quanto tenho de glifosato no estoque?",
                                List.of("InventoryTools.listInventoryItems", "InventoryTools.listStockMovements",
                                        "InventoryWriteTools.registerStockEntry", "InventoryWriteTools.adjustStock"))));
    }

    /** As duas consultas e as duas propostas (compra e ajuste); nada grava sem o Confirmar de quem pediu. */
    @Bean
    public ChatClient inventoryAgent(ChatClient.Builder builder, InventoryTools inventoryTools,
            InventoryWriteTools inventoryWriteTools, SessionService sessionService,
            DocumentMaskingAdvisor documentMasking) {
        return ToolsAgentFactory.createWith(builder, sessionService, documentMasking, inventoryTools,
                inventoryWriteTools);
    }
}
