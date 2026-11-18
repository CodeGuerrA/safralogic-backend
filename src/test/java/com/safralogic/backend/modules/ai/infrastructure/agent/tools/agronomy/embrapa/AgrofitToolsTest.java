package com.safralogic.backend.modules.ai.infrastructure.agent.tools.agronomy.embrapa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.model.ToolContext;

import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa.agrofit.AgrofitClient;
import com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa.agrofit.dto.AgrofitSearchResponse;
import com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa.agrofit.dto.AgrofitSearchResponse.DocumentoJson;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;

@ExtendWith(MockitoExtension.class)
class AgrofitToolsTest {

    @Mock
    private AgrofitClient agrofitClient;
    @Spy
    private ToolCallEventBus toolCallEventBus = new ToolCallEventBus();

    @InjectMocks
    private AgrofitTools tools;

    private static ToolContext context() {
        return new ToolContext(ExtractUtils.toolContext("req-1", "kc-dono"));
    }

    private static AgrofitSearchResponse product(List<DocumentoJson> documents) {
        return new AgrofitSearchResponse("123", List.of("Fungicida X"), null, null, null, null, null, null, null,
                null, null, documents);
    }

    /** O prompt manda reproduzir os links de bula e rótulo: a ferramenta precisa escrevê-los, a partir da API. */
    @Test
    void searchProdutosFormulados_writesBulaAndRotuloLinksFromTheApi() {
        when(agrofitClient.searchProdutosFormulados(any(), any(), any(), anyInt())).thenReturn(List.of(product(List.of(
                new DocumentoJson("Bula do produto", "Bula", "https://agrofit.example/bula.pdf"),
                new DocumentoJson("Rótulo do produto", "Rótulo", "https://agrofit.example/rotulo.pdf"),
                new DocumentoJson("Outro", "Ficha", "https://agrofit.example/ficha.pdf")))));

        String result = tools.searchProdutosFormulados("soja", "ferrugem", null, context());

        // Uma linha por documento: sem separador entre os links, o modelo não tem onde pôr "·" ou "|" (18/11/2026).
        assertThat(result).contains("| Bula | [Abrir bula](https://agrofit.example/bula.pdf) |",
                "| Rótulo | [Abrir rótulo](https://agrofit.example/rotulo.pdf) |");
        assertThat(result).doesNotContain("ficha.pdf");
    }

    @Test
    void searchProdutosFormulados_withoutDocuments_invents_noLink() {
        when(agrofitClient.searchProdutosFormulados(any(), any(), any(), anyInt()))
                .thenReturn(List.of(product(null)));

        String result = tools.searchProdutosFormulados("soja", "ferrugem", null, context());

        assertThat(result).doesNotContain("](").doesNotContain("| Bula |").doesNotContain("| Rótulo |");
    }
}
