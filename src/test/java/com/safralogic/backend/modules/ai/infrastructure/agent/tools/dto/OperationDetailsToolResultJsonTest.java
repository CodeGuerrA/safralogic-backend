package com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponseDetails;

/**
 * Os identificadores Java são em inglês, mas o JSON que a ferramenta da IA devolve (e que o modelo lê) mantém
 * os nomes de sempre.
 */
class OperationDetailsToolResultJsonTest {

    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @Test
    void javaNamesAreEnglish_andJsonKeepsTheOldNames() throws Exception {
        OperationDetailsToolResult details = OperationDetailsToolResult.from(new OperationResponseDetails("Plantio",
                LocalDate.of(2026, 3, 21), "A1", "Fazenda Sol", "Sorriso", "MT", "Ana"));

        JsonNode json = mapper.readTree(mapper.writeValueAsString(details));

        assertThat(details.type()).isEqualTo("Plantio");
        assertThat(details.fieldName()).isEqualTo("A1");
        assertThat(json.fieldNames()).toIterable().containsExactlyInAnyOrderElementsOf(
                List.of("tipo", "data", "nomeTalhao", "nomeFazenda", "cidade", "estado", "nomeProdutor"));
        assertThat(json.get("nomeTalhao").asText()).isEqualTo("A1");
        assertThat(json.get("nomeProdutor").asText()).isEqualTo("Ana");
        assertThat(json.get("tipo").asText()).isEqualTo("Plantio");
        assertThat(json.get("data").asText()).isEqualTo("2026-03-21");
        assertThat(json.get("nomeFazenda").asText()).isEqualTo("Fazenda Sol");
        assertThat(json.get("cidade").asText()).isEqualTo("Sorriso");
        assertThat(json.get("estado").asText()).isEqualTo("MT");
    }
}
