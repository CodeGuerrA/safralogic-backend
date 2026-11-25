package com.safralogic.backend.modules.reports.api.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.LongStream;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;

/**
 * O DTO é classe Lombok com @Getter e sem setters, enquanto o restante do projeto
 * usa record para @RequestBody. Esses testes existem para provar que o corpo JSON
 * da tela realmente chega preenchido ao controller — sem eles, uma falha de
 * binding apareceria só como 400 opaco em produção.
 */
class ReportRequestDTOTest {

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = JsonMapper.builder()
                // Igual ao application.properties: campo ausente num DTO de construtor vira o padrão do primitivo, não 400.
                .disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .addMixIn(ReportType.class, ReportTypeJsonMixin.class).build();
    }

    @Test
    @DisplayName("Payload completo da tela chega com todos os campos preenchidos")
    void should_BindAllFields_when_FullPayloadSent() throws Exception {
        String json = """
                {
                  "farmId": 7,
                  "fieldIds": [11, 12],
                  "cycleId": 3,
                  "type": "full-season",
                  "periodStart": "2026-01-01",
                  "periodEnd": "2026-06-30",
                  "observation": "Reunião semanal",
                  "useAi": true
                }
                """;

        ReportRequestDTO request = objectMapper.readValue(json, ReportRequestDTO.class);

        assertThat(request.getFarmId()).isEqualTo(7L);
        assertThat(request.getFieldIds()).containsExactly(11L, 12L);
        assertThat(request.getCycleId()).isEqualTo(3L);
        assertThat(request.getType()).isEqualTo(ReportType.FULL_SEASON);
        assertThat(request.getPeriodStart()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(request.getPeriodEnd()).isEqualTo(LocalDate.of(2026, 6, 30));
        assertThat(request.getObservation()).isEqualTo("Reunião semanal");
        assertThat(request.isUseAi()).isTrue();
    }

    @Test
    @DisplayName("Talhão sem safra envia cycleId nulo e o binding aceita")
    void should_AcceptNullCycle_when_FieldHasNoSeason() throws Exception {
        String json = """
                {"farmId": 7, "fieldIds": [11], "cycleId": null, "type": "visit"}
                """;

        ReportRequestDTO request = objectMapper.readValue(json, ReportRequestDTO.class);

        assertThat(request.getCycleId()).isNull();
        assertThat(request.getType()).isEqualTo(ReportType.VISIT);
    }

    @Test
    @DisplayName("Sem useAi no corpo, o relatório sai sem IA")
    void should_DefaultToFalse_when_UseAiAbsent() throws Exception {
        String json = """
                {"farmId": 7, "fieldIds": [11], "cycleId": 3, "type": "management"}
                """;

        ReportRequestDTO request = objectMapper.readValue(json, ReportRequestDTO.class);

        assertThat(request.isUseAi()).isFalse();
    }

    @Test
    @DisplayName("O tipo aceita tanto o valor do select quanto o nome da constante")
    void should_AcceptBothForms_when_TypeDeserialized() throws Exception {
        assertThat(ReportType.fromValue("full-season")).isEqualTo(ReportType.FULL_SEASON);
        assertThat(ReportType.fromValue("FULL_SEASON")).isEqualTo(ReportType.FULL_SEASON);
        assertThat(ReportType.fromValue("visit")).isEqualTo(ReportType.VISIT);

        String json = """
                {"farmId": 1, "fieldIds": [1], "type": "MANAGEMENT"}
                """;
        assertThat(objectMapper.readValue(json, ReportRequestDTO.class).getType())
                .isEqualTo(ReportType.MANAGEMENT);
    }

    // ---- Limites do pedido (Bean Validation) ----

    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    private static ReportRequestDTO.ReportRequestDTOBuilder validRequest() {
        return ReportRequestDTO.builder().farmId(1L).fieldIds(List.of(11L)).type(ReportType.VISIT);
    }

    private static Set<String> violatedFields(ReportRequestDTO request) {
        return VALIDATOR.validate(request).stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(java.util.stream.Collectors.toSet());
    }

    @Test
    @DisplayName("Observação acima de 2000 caracteres é recusada antes de estourar a coluna")
    void should_RejectObservationLongerThanTheColumn() {
        assertThat(violatedFields(validRequest().observation("x".repeat(2000)).build())).isEmpty();
        assertThat(violatedFields(validRequest().observation("x".repeat(2001)).build())).contains("observation");
    }

    @Test
    @DisplayName("Período invertido é recusado, em vez de gerar relatório vazio")
    void should_RejectPeriodStartAfterPeriodEnd() {
        assertThat(violatedFields(validRequest().periodStart(LocalDate.of(2026, 9, 30))
                .periodEnd(LocalDate.of(2026, 9, 1)).build())).contains("periodConsistent");
        assertThat(violatedFields(validRequest().periodStart(LocalDate.of(2026, 9, 1))
                .periodEnd(LocalDate.of(2026, 9, 1)).build())).isEmpty();
        assertThat(violatedFields(validRequest().periodStart(LocalDate.of(2026, 9, 1)).build())).isEmpty();
    }

    @Test
    @DisplayName("fieldIds tem teto e não aceita elemento nulo")
    void should_CapFieldIds_andRejectNullElements() {
        List<Long> tooMany = LongStream.rangeClosed(1, 101).boxed().toList();
        assertThat(violatedFields(validRequest().fieldIds(tooMany).build())).contains("fieldIds");
        assertThat(violatedFields(validRequest().fieldIds(Arrays.asList(11L, null)).build()))
                .anyMatch(path -> path.startsWith("fieldIds"));
    }

    @Test
    void everyFieldOfTheRequest_reachesTheApplication() {
        ReportRequestDTO request = ReportRequestDTO.builder().farmId(1L).fieldIds(List.of(10L, 11L)).cycleId(5L)
                .type(ReportType.VISIT)
                .periodStart(LocalDate.of(2026, 9, 1)).periodEnd(LocalDate.of(2026, 9, 30))
                .observation("Conferir a adubação").useAi(true)
                .clientRequestId(UUID.fromString("610c5ef8-6cce-4e13-8ed8-fa3ca84ffba6")).build();

        // Campo novo no corpo da rota que não chegar ao pedido da aplicação falha aqui.
        assertThat(request).usingRecursiveComparison().isEqualTo(request.toDomainRequest());
    }
}
