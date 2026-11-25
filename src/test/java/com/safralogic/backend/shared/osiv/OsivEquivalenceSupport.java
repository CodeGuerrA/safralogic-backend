package com.safralogic.backend.shared.osiv;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.safralogic.backend.SafraLogicBackendApplication;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.entity.AgriculturalLibraryJpaEntity;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.infrastructure.repository.entity.CycleJpaEntity;
import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;
import com.safralogic.backend.modules.producer.domain.enums.DocumentType;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;
import com.safralogic.backend.modules.visit.domain.enums.SeverityLevel;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.infrastructure.repository.entity.VisitDiagnosticItemJpaEntity;
import com.safralogic.backend.modules.visit.infrastructure.repository.entity.VisitJpaEntity;

/**
 * Oráculo de equivalência do OSIV (Open EntityManager in View): semeia dados que cobrem as 10 associações
 * preguiçosas do projeto, com os casos de borda (fazenda sem talhão, produtor sem fazenda, talhão sem safra,
 * visita sem item, operação de talhão sem safra), chama os GET de leitura que as tocam e compara o JSON de cada
 * resposta com o instantâneo gravado com o OSIV LIGADO ({@code resources/osiv/equivalence-snapshot.json}).
 * As duas subclasses (ligado e desligado) rodam o mesmo cenário: se o JSON mudar, é defeito de dado.
 * Os timestamps de auditoria ({@code *At}) variam a cada execução e ficam fora da comparação; o cursor do sync
 * os codifica e também. Gravar de novo o instantâneo: {@code -Dosiv.record=true} na subclasse com OSIV ligado.
 */
@SpringBootTest(classes = SafraLogicBackendApplication.class)
@AutoConfigureMockMvc
@TestPropertySource(locations = "file:src/main/resources/application.properties", properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:1/jwks",
        "spring.jpa.show-sql=false",
        // O SET search_path de produção é sintaxe do PostgreSQL; no H2 o caminho dos schemas vem do h2-init.sql.
        "spring.datasource.hikari.connection-init-sql=SELECT 1",
        // Segredos que o application.properties de produção lê do ambiente e não têm padrão.
        "keycloak.client-secret=teste", "spring.mail.username=teste", "spring.mail.password=teste",
        "storage.secret-key=teste", "agroapi.client-id=teste", "agroapi.client-secret=teste",
        "app.security.document-pepper=pepper-de-teste-com-tamanho-suficiente", "spring.ai.anthropic.api-key=teste",
        "app.web.base-url=https://app.teste.exemplo" })
abstract class OsivEquivalenceSupport {

    private static final String OWNER = "oracle-user";
    private static final Path SNAPSHOT = Path.of("src/test/resources/osiv/equivalence-snapshot.json");
    private static final ObjectMapper JSON = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    @Autowired private MockMvc mvc;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private EntityManagerFactory entityManagerFactory;
    @Autowired private EntityManager entityManager;
    @Autowired private org.springframework.context.ApplicationContext context;

    private final Map<String, Long> ids = new LinkedHashMap<>();

    /** Dado o modo, grava (OSIV ligado e -Dosiv.record=true) ou compara o instantâneo. */
    abstract boolean osivEnabled();

    @Test
    void readEndpointsAnswerTheSameJson_whateverTheOsivMode() throws Exception {
        // Prova de que o modo pedido é o modo ativo: o interceptor do OSIV só existe com a propriedade ligada.
        assertThat(context.getBeansOfType(org.springframework.orm.jpa.support.OpenEntityManagerInViewInterceptor.class))
                .as("OpenEntityManagerInViewInterceptor registrado").hasSize(osivEnabled() ? 1 : 0);
        seed();
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);

        Map<String, JsonNode> actual = new LinkedHashMap<>();
        Map<String, Long> statements = new LinkedHashMap<>();
        for (Call call : scenario()) {
            statistics.clear();
            var builder = request(call.method(), call.path()).with(jwt().jwt(j -> j.subject(OWNER)));
            if (call.body() != null) {
                builder.contentType(MediaType.APPLICATION_JSON).content(call.body());
            }
            MvcResult result = mvc.perform(builder).andReturn();
            String key = "%02d %s %s".formatted(actual.size(), call.method(), call.path());
            statements.put(key, statistics.getPrepareStatementCount());
            ObjectNode entry = JSON.createObjectNode();
            entry.put("status", result.getResponse().getStatus());
            String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
            entry.set("body", body.isBlank() ? JSON.nullNode() : normalize(JSON.readTree(body)));
            actual.put(key, entry);
        }
        Files.createDirectories(Path.of("target/osiv"));
        Files.writeString(Path.of("target/osiv/statements-" + (osivEnabled() ? "on" : "off") + ".json"),
                JSON.writeValueAsString(statements));

        // Um endpoint que responde 500/401/404 não prova nada: todas as chamadas do cenário têm de dar 2xx.
        actual.forEach((path, entry) -> assertThat(entry.get("status").asInt() / 100)
                .as("status de %s: %s", path, entry.get("body")).isEqualTo(2));

        if (osivEnabled() && Boolean.getBoolean("osiv.record")) {
            Files.writeString(SNAPSHOT, JSON.writeValueAsString(actual));
            return;
        }
        JsonNode expected = JSON.readTree(Files.readString(SNAPSHOT));
        assertThat(actual.keySet()).containsExactlyElementsOf(iterable(expected.fieldNames()));
        actual.forEach((path, node) -> assertThat(pretty(node)).as("JSON de %s", path).isEqualTo(pretty(expected.get(path))));
    }

    private record Call(HttpMethod method, String path, String body) {
    }

    /** Leituras, depois escritas que passam pelos adapters, depois as leituras de novo (o que a escrita mudou). */
    private List<Call> scenario() {
        List<Call> calls = new ArrayList<>();
        reads().forEach(path -> calls.add(new Call(HttpMethod.GET, path, null)));
        calls.addAll(writes());
        List<String> deleted = List.of("/farms/" + id("farmWithoutField"), "farmId=" + id("farmWithoutField"),
                "/operations/" + id("operationSpraying"), "/visits/" + id("visitWithoutItem"));
        reads().stream().filter(path -> deleted.stream().noneMatch(d -> path.endsWith(d))).forEach(
                path -> calls.add(new Call(HttpMethod.GET, path, null)));
        return calls;
    }

    private List<Call> writes() {
        return List.of(
                new Call(HttpMethod.PUT, "/api/v1/producers/" + id("producerWithFarms"), """
                        {"name":"Ana Produtora Editada","email":"ana.editada@teste.com","whatsapp":"(34) 99999-0000","cpf":"52998224725"}"""),
                new Call(HttpMethod.PUT, "/api/v1/farms/" + id("farmWithFields"), """
                        {"name":"Fazenda Editada","city":"Araguari","state":"MG"}"""),
                new Call(HttpMethod.PUT, "/api/v1/fields/" + id("fieldBusy"), """
                        {"identification":"A1 editado","area":12.5,"currentCrop":"Milho","soilType":"Arenoso"}"""),
                new Call(HttpMethod.PUT, "/api/v1/visits/" + id("visitWithTwoItems"), """
                        {"title":"Visita editada","diagnostico":"d","atividades":"a","proximasEtapas":"p",
                         "diagnosticItems":[{"libraryItemId":%d,"nivel":"LEVE"},{"name":"Praga nova","nivel":"MODERADO"}]}"""
                        .formatted(id("libraryDisease"))),
                new Call(HttpMethod.POST, "/api/v1/operations", """
                        {"fieldId":%d,"type":"SPRAYING","date":"2026-04-10","time":"07:00:00","area":5.5}"""
                        .formatted(id("fieldBusy"))),
                new Call(HttpMethod.DELETE, "/api/v1/operations/" + id("operationSpraying"), null),
                new Call(HttpMethod.DELETE, "/api/v1/visits/" + id("visitWithoutItem"), null),
                new Call(HttpMethod.DELETE, "/api/v1/farms/" + id("farmWithoutField"), null));
    }

    private List<String> reads() {
        List<String> paths = new ArrayList<>();
        paths.add("/api/v1/producers");
        paths.add("/api/v1/producers?size=1&page=1");
        paths.add("/api/v1/producers?sort=name,desc");
        paths.add("/api/v1/producers/" + id("producerWithFarms"));
        paths.add("/api/v1/producers/" + id("producerWithoutFarm"));
        paths.add("/api/v1/producers/search?query=Ana");
        paths.add("/api/v1/farms");
        paths.add("/api/v1/farms?size=2&page=1");
        paths.add("/api/v1/farms?producerId=" + id("producerWithFarms"));
        paths.add("/api/v1/farms?producerId=" + id("producerWithoutFarm"));
        paths.add("/api/v1/farms/" + id("farmWithFields"));
        paths.add("/api/v1/farms/" + id("farmWithoutField"));
        paths.add("/api/v1/fields");
        paths.add("/api/v1/fields?size=2&page=1");
        paths.add("/api/v1/fields?farmId=" + id("farmWithFields"));
        paths.add("/api/v1/fields?farmId=" + id("farmWithoutField"));
        paths.add("/api/v1/fields/" + id("fieldBusy"));
        paths.add("/api/v1/fields/" + id("fieldEmpty"));
        paths.add("/api/v1/fields/" + id("fieldWithOpenCycleOnly"));
        paths.add("/api/v1/fields/" + id("fieldBusy") + "/cycles");
        paths.add("/api/v1/fields/" + id("fieldEmpty") + "/cycles");
        paths.add("/api/v1/fields/" + id("fieldBusy") + "/cycles/results");
        paths.add("/api/v1/fields/" + id("fieldEmpty") + "/cycles/results");
        paths.add("/api/v1/cycles/" + id("cycleCompleted"));
        paths.add("/api/v1/cycles/" + id("cycleActive"));
        paths.add("/api/v1/cycles/" + id("cycleCompleted") + "/result");
        paths.add("/api/v1/cycles/" + id("cycleActive") + "/result");
        paths.add("/api/v1/operations");
        paths.add("/api/v1/operations?size=2&page=1");
        paths.add("/api/v1/cycles/" + id("cycleActive") + "/operations");
        paths.add("/api/v1/cycles/" + id("cycleCompleted") + "/operations");
        paths.add("/api/v1/operations/" + id("operationPlanting"));
        paths.add("/api/v1/operations/" + id("operationSpraying"));
        paths.add("/api/v1/operations/" + id("operationOfFieldWithoutCycle"));
        paths.add("/api/v1/visits");
        paths.add("/api/v1/visits?size=2&page=1");
        paths.add("/api/v1/visits?fieldId=" + id("fieldBusy"));
        paths.add("/api/v1/cycles/" + id("cycleActive") + "/visits");
        paths.add("/api/v1/cycles/" + id("cycleCompleted") + "/visits");
        paths.add("/api/v1/fields/" + id("fieldBusy") + "/visits");
        paths.add("/api/v1/fields/" + id("fieldEmpty") + "/visits");
        paths.add("/api/v1/visits/" + id("visitWithTwoItems"));
        paths.add("/api/v1/visits/" + id("visitWithoutItem"));
        paths.add("/api/v1/visits/" + id("visitFinalized"));
        paths.add("/api/v1/agricultural-libraries");
        for (String entity : List.of("library", "producers", "farms", "fields", "cycles", "operations", "visits")) {
            paths.add("/api/v1/sync/changes/" + entity + "?limit=500");
        }
        return paths;
    }

    private Long id(String key) {
        return ids.get(key);
    }

    private void seed() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            ProducerJpaEntity withFarms = producer("Ana Produtora", "ana@teste.com", OWNER);
            ProducerJpaEntity withoutFarm = producer("Bruno Sem Fazenda", "bruno@teste.com", OWNER);
            ProducerJpaEntity ofSomeoneElse = producer("Ana Alheia", "alheia@teste.com", "other-user");
            persist(withFarms, withoutFarm, ofSomeoneElse);
            ids.put("producerWithFarms", withFarms.getId());
            ids.put("producerWithoutFarm", withoutFarm.getId());

            FarmJpaEntity farmWithFields = farm("Fazenda Boa Vista", withFarms);
            FarmJpaEntity farmWithoutField = farm("Fazenda Vazia", withFarms);
            FarmJpaEntity farmWithOneField = farm("Fazenda do Vale", withFarms);
            persist(farmWithFields, farmWithoutField, farmWithOneField);
            ids.put("farmWithFields", farmWithFields.getId());
            ids.put("farmWithoutField", farmWithoutField.getId());

            FieldJpaEntity fieldBusy = field("A1", farmWithFields);
            FieldJpaEntity fieldEmpty = field("A2", farmWithFields);
            FieldJpaEntity fieldWithOpenCycleOnly = field("B1", farmWithOneField);
            persist(fieldBusy, fieldEmpty, fieldWithOpenCycleOnly);
            ids.put("fieldBusy", fieldBusy.getId());
            ids.put("fieldEmpty", fieldEmpty.getId());
            ids.put("fieldWithOpenCycleOnly", fieldWithOpenCycleOnly.getId());

            CycleJpaEntity cycleCompleted = cycle("Soja 2025", fieldBusy, CycleStatus.COMPLETED, LocalDate.of(2025, 9, 20));
            cycleCompleted.setEndDate(LocalDate.of(2026, 2, 10));
            cycleCompleted.setHarvestedBags(new BigDecimal("1200.00"));
            cycleCompleted.setHarvestedAreaHectares(new BigDecimal("10.0000"));
            cycleCompleted.setSalePricePerBag(new BigDecimal("130.00"));
            CycleJpaEntity cycleActive = cycle("Milho 2026", fieldBusy, CycleStatus.ACTIVE, LocalDate.of(2026, 3, 1));
            CycleJpaEntity cycleOfOtherField = cycle("Soja 2026", fieldWithOpenCycleOnly, CycleStatus.ACTIVE,
                    LocalDate.of(2026, 9, 25));
            persist(cycleCompleted, cycleActive, cycleOfOtherField);
            ids.put("cycleCompleted", cycleCompleted.getId());
            ids.put("cycleActive", cycleActive.getId());

            OperationJpaEntity planting = operation(fieldBusy, cycleActive.getId(), OperationType.PLANTING,
                    OperationStatus.PENDING, LocalDate.of(2026, 3, 5));
            OperationJpaEntity spraying = operation(fieldBusy, cycleActive.getId(), OperationType.SPRAYING,
                    OperationStatus.COMPLETED, LocalDate.of(2026, 3, 20));
            spraying.setCost(new BigDecimal("450.50"));
            OperationJpaEntity harvest = operation(fieldBusy, cycleCompleted.getId(), OperationType.HARVESTING,
                    OperationStatus.COMPLETED, LocalDate.of(2026, 2, 8));
            OperationJpaEntity withoutCycle = operation(fieldWithOpenCycleOnly, null, OperationType.OTHER,
                    OperationStatus.PENDING, LocalDate.of(2026, 10, 1));
            persist(planting, spraying, harvest, withoutCycle);
            ids.put("operationPlanting", planting.getId());
            ids.put("operationSpraying", spraying.getId());
            ids.put("operationOfFieldWithoutCycle", withoutCycle.getId());

            AgriculturalLibraryJpaEntity pest = library("Lagarta-do-cartucho", AgriculturalLibraryType.PEST);
            AgriculturalLibraryJpaEntity disease = library("Ferrugem asiática", AgriculturalLibraryType.DISEASE);
            persist(pest, disease);
            ids.put("libraryPest", pest.getId());
            ids.put("libraryDisease", disease.getId());

            VisitJpaEntity twoItems = visit("Visita com dois itens", fieldBusy.getId(), cycleActive.getId(),
                    VisitStatus.OPEN, LocalDate.of(2026, 3, 22));
            addItem(twoItems, pest, SeverityLevel.LEVE);
            addItem(twoItems, disease, SeverityLevel.SEVERO);
            VisitJpaEntity withoutItem = visit("Visita sem item", fieldBusy.getId(), cycleActive.getId(),
                    VisitStatus.OPEN, LocalDate.of(2026, 3, 25));
            VisitJpaEntity finalized = visit("Visita finalizada", fieldWithOpenCycleOnly.getId(), cycleOfOtherField.getId(),
                    VisitStatus.FINALIZED, LocalDate.of(2026, 10, 2));
            addItem(finalized, pest, SeverityLevel.MODERADO);
            persist(twoItems, withoutItem, finalized);
            ids.put("visitWithTwoItems", twoItems.getId());
            ids.put("visitWithoutItem", withoutItem.getId());
            ids.put("visitFinalized", finalized.getId());
        });
        entityManager.clear();
    }

    private void persist(Object... entities) {
        for (Object entity : entities) {
            entityManager.persist(entity);
        }
        entityManager.flush();
    }

    private static ProducerJpaEntity producer(String name, String email, String userId) {
        return ProducerJpaEntity.builder().name(name).email(email).document("hash-" + UUID.randomUUID())
                .documentType(DocumentType.CPF).userId(userId).build();
    }

    private static FarmJpaEntity farm(String name, ProducerJpaEntity producer) {
        return FarmJpaEntity.builder().name(name).city("Uberlândia").state("MG").producerId(producer.getId()).userId(OWNER).build();
    }

    private static FieldJpaEntity field(String identification, FarmJpaEntity farm) {
        return FieldJpaEntity.builder().farmId(farm.getId()).identification(identification).area(new BigDecimal("10.0000"))
                .soilType("Argiloso").currentCrop("Soja").createdBy(OWNER).build();
    }

    private static CycleJpaEntity cycle(String name, FieldJpaEntity field, CycleStatus status, LocalDate start) {
        return CycleJpaEntity.builder().fieldId(field.getId()).name(name).culture("Soja").startDate(start).status(status)
                .createdBy(OWNER).build();
    }

    private static OperationJpaEntity operation(FieldJpaEntity field, Long cycleId, OperationType type,
            OperationStatus status, LocalDate date) {
        return OperationJpaEntity.builder().fieldId(field.getId()).cycleId(cycleId).type(type).status(status).date(date)
                .time(LocalTime.of(8, 30)).area(new BigDecimal("10.00")).createdBy(OWNER).build();
    }

    private static AgriculturalLibraryJpaEntity library(String name, AgriculturalLibraryType type) {
        AgriculturalLibraryJpaEntity library = new AgriculturalLibraryJpaEntity();
        library.setName(name);
        library.setType(type);
        library.setUserId(OWNER);
        return library;
    }

    private static VisitJpaEntity visit(String title, Long fieldId, Long cycleId, VisitStatus status, LocalDate date) {
        return VisitJpaEntity.builder().fieldId(fieldId).cycleId(cycleId).title(title).date(date)
                .startTime(LocalTime.of(9, 0)).userId(OWNER).status(status).build();
    }

    private static void addItem(VisitJpaEntity visit, AgriculturalLibraryJpaEntity library, SeverityLevel severity) {
        visit.getDiagnosticItems().add(
                VisitDiagnosticItemJpaEntity.builder().visit(visit).agriLibraryId(library.getId()).severity(severity).build());
    }

    /** Tira o que varia a cada execução (auditoria e cursor); o resto fica como veio. */
    private static JsonNode normalize(JsonNode node) {
        if (node.isObject()) {
            ObjectNode copy = JSON.createObjectNode();
            Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> field = fields.next();
                String name = field.getKey();
                if (name.endsWith("At") || name.equals("cursor") || name.equals("nextCursor")) {
                    continue;
                }
                if (name.equals("etags")) {
                    // O valor do ETag é derivado do timestamp de auditoria; ficam só os ids que o têm.
                    ArrayNode etagged = JSON.createArrayNode();
                    field.getValue().fieldNames().forEachRemaining(etagged::add);
                    copy.set("etaggedIds", etagged);
                    continue;
                }
                copy.set(name, normalize(field.getValue()));
            }
            return copy;
        }
        if (node.isArray()) {
            List<JsonNode> items = new ArrayList<>();
            node.forEach(item -> items.add(normalize(item)));
            if (!items.isEmpty() && items.stream().allMatch(item -> item.isObject() && item.has("nivel"))) {
                // Itens de diagnóstico vêm de um HashSet de entidades (hashCode por identidade): a ordem muda
                // de uma execução para outra, até dentro da mesma execução com OSIV ligado (a visita 1 sai
                // [2,1] na ficha e [1,2] no sync). A ordem não é contrato; o que importa é o conjunto.
                items.sort(java.util.Comparator.comparingLong(item -> item.get("id").asLong()));
            }
            ArrayNode copy = JSON.createArrayNode();
            items.forEach(copy::add);
            return copy;
        }
        return node;
    }

    private static String pretty(JsonNode node) {
        try {
            return JSON.writeValueAsString(node);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static List<String> iterable(Iterator<String> iterator) {
        List<String> list = new ArrayList<>();
        iterator.forEachRemaining(list::add);
        return list;
    }
}
