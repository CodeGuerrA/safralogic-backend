package com.safralogic.backend.modules.visit.api.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.introspect.BeanPropertyDefinition;
import tools.jackson.databind.json.JsonMapper;
import com.safralogic.backend.modules.operation.api.dto.request.CreateOperationRequest;
import com.safralogic.backend.modules.operation.api.dto.request.UpdateOperationRequest;
import com.safralogic.backend.modules.operation.api.dto.response.OperationResponse;
import com.safralogic.backend.modules.visit.api.dto.request.CreateVisitRequest;
import com.safralogic.backend.modules.visit.api.dto.request.DiagnosticItemRequest;
import com.safralogic.backend.modules.visit.api.dto.request.UpdateVisitRequest;
import com.safralogic.backend.modules.visit.api.dto.response.DiagnosticItemResponse;
import com.safralogic.backend.modules.visit.api.dto.response.VisitResponse;
import com.safralogic.backend.modules.visit.domain.enums.SeverityLevel;

/**
 * Os identificadores Java da visita e da operação são em inglês, mas o web e o app já usam as chaves JSON de
 * sempre (horaInicio, proximasEtapas, fotos, nivel, visitaVinculada...). Aqui ficam fixadas as chaves que saem nas
 * respostas e as que entram nas requisições: renomear um campo Java sem manter a chave quebra os clientes.
 * Os nomes em português ficam por compatibilidade.
 */
class VisitOperationJsonContractTest {

    private final ObjectMapper mapper = JsonMapper.builder().build();
    /** Recusa chave desconhecida: se a requisição só aceitasse o nome novo, a chave antiga estouraria aqui. */
    private final ObjectMapper strict = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();

    private List<String> responseKeys(Class<?> type) {
        var config = mapper.serializationConfig();
        var introspector = config.classIntrospectorInstance().forOperation(config);
        var javaType = mapper.constructType(type);
        return introspector.introspectForSerialization(javaType, introspector.introspectClassAnnotations(javaType))
                .findProperties().stream().map(BeanPropertyDefinition::getName).toList();
    }

    @Test
    void visitResponse_keepsTheKeysTheClientsRead() {
        assertThat(responseKeys(VisitResponse.class)).containsExactlyInAnyOrder(
                "id", "fieldId", "cycleId", "title", "date", "horaInicio", "dataFim", "horaFim", "diagnostico",
                "atividades", "proximasEtapas", "fotos", "usuarioId", "status", "diagnosticItems", "createdAt",
                "updatedAt");
    }

    @Test
    void diagnosticItemResponse_keepsNivel() {
        assertThat(responseKeys(DiagnosticItemResponse.class)).containsExactlyInAnyOrder("id", "name", "type", "nivel");
    }

    @Test
    void operationResponse_keepsVisitaVinculada() {
        List<String> keys = responseKeys(OperationResponse.class);

        assertThat(keys).contains("visitaVinculada").doesNotContain("linkedVisitId");
    }

    @Test
    void createVisitRequest_acceptsTheOldKeys() throws Exception {
        CreateVisitRequest request = strict.readValue("""
                {"title":"V","date":"2026-03-19","diagnostico":"D","atividades":"A","proximasEtapas":"P",
                 "diagnosticItems":[{"name":"Ferrugem","nivel":"MODERADO","libraryItemId":12}],
                 "clientRequestId":"0b9d2c1e-6f64-4a53-8d1b-2a1f3c4d5e6f","cycleId":10,
                 "startedAt":"2026-11-03T08:15:00-03:00"}""", CreateVisitRequest.class);

        assertThat(request.diagnosis()).isEqualTo("D");
        assertThat(request.activities()).isEqualTo("A");
        assertThat(request.nextSteps()).isEqualTo("P");
        assertThat(request.diagnosticItems()).singleElement()
                .satisfies(item -> assertThat(item.severity()).isEqualTo(SeverityLevel.MODERADO));
    }

    @Test
    void updateVisitRequest_acceptsTheOldKeys() throws Exception {
        UpdateVisitRequest request = strict.readValue("""
                {"title":"V","diagnostico":"D","atividades":"A","proximasEtapas":"P","diagnosticItems":[],
                 "fotos":["fotos-21-03-2026-a.jpg"]}""", UpdateVisitRequest.class);

        assertThat(request.diagnosis()).isEqualTo("D");
        assertThat(request.activities()).isEqualTo("A");
        assertThat(request.nextSteps()).isEqualTo("P");
        assertThat(request.photos()).containsExactly("fotos-21-03-2026-a.jpg");
    }

    @Test
    void diagnosticItemRequest_acceptsNivel() throws Exception {
        DiagnosticItemRequest item = strict.readValue("""
                {"name":"Ferrugem","nivel":"SEVERO","libraryItemId":3}""", DiagnosticItemRequest.class);

        assertThat(item.severity()).isEqualTo(SeverityLevel.SEVERO);
    }

    @Test
    void operationRequests_acceptVisitaVinculada() throws Exception {
        CreateOperationRequest create = strict.readValue("""
                {"fieldId":1,"type":"PLANTING","date":"2026-03-21","time":"10:00:00","area":1.5,
                 "visitaVinculada":7}""", CreateOperationRequest.class);
        UpdateOperationRequest update = strict.readValue("""
                {"visitaVinculada":8}""", UpdateOperationRequest.class);

        assertThat(create.linkedVisitId()).isEqualTo(7L);
        assertThat(update.linkedVisitId()).isEqualTo(8L);
    }
}
