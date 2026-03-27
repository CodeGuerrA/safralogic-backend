package com.safralogic.backend.modules.ai.infrastructure.tools;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.RespondeAgro;
import com.safralogic.backend.modules.ai.infrastructure.external.embrapa.RespondeAgroApiResult;

@ExtendWith(MockitoExtension.class)
class RespondeAgroApiToolsTest {

    @Mock
    private RespondeAgro respondeAgro;
    @InjectMocks
    private RespondeAgroApiTools agroApiTools;

    @Test
    @DisplayName("Deve formatar resultados da API em texto estruturado")
    void should_format_results_as_structured_text() {
        when(respondeAgro.search("ferrugem soja", 4)).thenReturn(List.of(
                new RespondeAgroApiResult("Como controlar ferrugem?", "Use fungicida.", "Soja", "Doencas", 2019)));

        String result = agroApiTools.searchAgroKnowledge("ferrugem soja");

        assertThat(result).contains("Found 1 result");
        assertThat(result).contains("Book: Soja");
        assertThat(result).contains("Q: Como controlar ferrugem?");
        assertThat(result).contains("A: Use fungicida.");
    }

    @Test
    @DisplayName("Deve retornar mensagem quando nenhum resultado é encontrado")
    void should_return_no_results_message_when_empty() {
        when(respondeAgro.search("xyz123", 4)).thenReturn(List.of());

        String result = agroApiTools.searchAgroKnowledge("xyz123");

        assertThat(result).contains("No results found");
    }
}
