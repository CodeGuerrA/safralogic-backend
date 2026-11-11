package com.safralogic.backend.modules.reports.api.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;

import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;

/**
 * O enum do domínio não tem anotação do Jackson; o contrato JSON vem do mixin da borda, achado pelo Spring Boot
 * no ObjectMapper da aplicação. Aqui se prova, nesse mapper, que ele continua igual ao de antes.
 */
@JsonTest
class ReportTypeJsonContractTest {

    @Autowired
    private ObjectMapper mapper;

    @Test
    void serializesAsTheWireValue() throws Exception {
        assertThat(mapper.writeValueAsString(ReportType.VISIT)).isEqualTo("\"visit\"");
        assertThat(mapper.writeValueAsString(ReportType.MANAGEMENT)).isEqualTo("\"management\"");
        assertThat(mapper.writeValueAsString(ReportType.FULL_SEASON)).isEqualTo("\"full-season\"");
    }

    @Test
    void acceptsTheWireValueAndTheConstantName() throws Exception {
        assertThat(mapper.readValue("\"full-season\"", ReportType.class)).isEqualTo(ReportType.FULL_SEASON);
        assertThat(mapper.readValue("\"FULL_SEASON\"", ReportType.class)).isEqualTo(ReportType.FULL_SEASON);
        assertThat(mapper.readValue("\"Visit\"", ReportType.class)).isEqualTo(ReportType.VISIT);
    }

    @Test
    void nullStaysNull() throws Exception {
        assertThat(mapper.readValue("null", ReportType.class)).isNull();
        assertThat(mapper.readValue("{\"type\":null}", Holder.class).type()).isNull();
    }

    @Test
    void unknownValueFailsWithTheSameMessage() {
        assertThatThrownBy(() -> mapper.readValue("\"weekly\"", ReportType.class))
                .isInstanceOf(JsonMappingException.class)
                .hasMessageContaining("Tipo de relatório desconhecido: weekly");
    }

    private record Holder(ReportType type) {
    }
}
