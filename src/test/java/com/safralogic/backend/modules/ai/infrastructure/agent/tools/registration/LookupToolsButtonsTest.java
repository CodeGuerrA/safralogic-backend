package com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver;
import com.safralogic.backend.modules.farm.application.facade.FarmDetailsLister;
import com.safralogic.backend.modules.farm.application.facade.FarmNameLookup;
import com.safralogic.backend.modules.farm.application.facade.FarmReader;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.FieldDetailsLister;
import com.safralogic.backend.modules.field.application.facade.FieldLister;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.producer.application.facade.ProducerReader;
import com.safralogic.backend.modules.producer.domain.entity.Producer;

/**
 * "Me mostre as fazendas" e "os talhões": além da lista, o quadro de botões. O valor de cada botão, de volta como
 * texto, acha exatamente aquele registro: a fazenda abre o menu dela, o talhão abre as operações dele.
 */
class LookupToolsButtonsTest {

    private static final String USER = "kc-dono";
    private static final Pattern QUOTED = Pattern.compile("\\\\\"(.+?)\\\\\"");

    private final List<String> events = new ArrayList<>();
    private final ToolCallEventBus bus = new ToolCallEventBus() {
        @Override
        public void emit(String requestId, String eventJson) {
            events.add(eventJson);
        }
    };
    private final FarmNameLookup farmLookup = mock(FarmNameLookup.class);
    private final ProducerReader producers = mock(ProducerReader.class);
    private final FarmReader farmReader = mock(FarmReader.class);
    private final FieldLister fieldLister = mock(FieldLister.class);
    private final FarmNameResolver farmResolver = new FarmNameResolver(farmLookup, producers);
    private final FieldNameResolver fieldResolver = new FieldNameResolver(fieldLister, farmReader);
    private final ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", USER));

    private final Farm anaEsperanca = Farm.builder().id(1L).name("Esperança").producerId(10L).build();
    private final Farm joaoEsperanca = Farm.builder().id(2L).name("Esperança").producerId(20L).build();

    @BeforeEach
    void ownerHasTwoFarmsWithTheSameName() {
        List<Farm> farms = List.of(anaEsperanca, joaoEsperanca);
        when(farmLookup.listFarms(eq(USER), anyInt())).thenReturn(farms);
        when(farmLookup.searchFarmsByName(eq("Esperança"), eq(USER))).thenReturn(farms);
        when(producers.findProducerById(10L, USER)).thenReturn(Producer.builder().id(10L).name("Ana Lima").build());
        when(producers.findProducerById(20L, USER)).thenReturn(Producer.builder().id(20L).name("João Reis").build());
        when(farmReader.findFarmById(1L, USER)).thenReturn(anaEsperanca);
        when(farmReader.findFarmById(2L, USER)).thenReturn(joaoEsperanca);
    }

    /** Os textos entre aspas dos valores dos botões, na ordem do quadro. */
    private List<String> quotedValues() {
        String choices = events.stream().filter(e -> e.contains("\"event\":\"choices\"")).reduce((a, b) -> b).orElseThrow();
        List<String> found = new ArrayList<>();
        Matcher matcher = QUOTED.matcher(choices);
        while (matcher.find()) {
            found.add(matcher.group(1));
        }
        return found;
    }

    @Test
    void getFarms_asButtons_eachButtonOpensTheMenuOfThatFarm_andItsLabelFindsExactlyIt() {
        FarmLookupTools tools = new FarmLookupTools(mock(FarmDetailsLister.class), bus, farmResolver);

        tools.getFarms(true, context);

        assertThat(events).anyMatch(e -> e.contains("\"value\":\"O que posso ver na fazenda \\\"Esperança, produtor Ana Lima\\\"?\""));
        List<String> labels = quotedValues();
        assertThat(labels).containsExactly("Esperança, produtor Ana Lima", "Esperança, produtor João Reis");
        assertThat(farmResolver.resolve(USER, labels.get(0)).farm()).isSameAs(anaEsperanca);
        assertThat(farmResolver.resolve(USER, labels.get(1)).farm()).isSameAs(joaoEsperanca);
    }

    @Test
    void getFarms_withoutAskingForButtons_showsNone() {
        new FarmLookupTools(mock(FarmDetailsLister.class), bus, farmResolver).getFarms(null, context);

        assertThat(events).noneMatch(e -> e.contains("\"event\":\"choices\""));
    }

    @Test
    void listFields_asButtons_onlyTheFieldsOfThatFarm_eachLabelFindsExactlyThatField() {
        Field ofAna = Field.builder().id(7L).farmId(1L).identification("Talhão 1").build();
        Field ofJoao = Field.builder().id(8L).farmId(2L).identification("Talhão 1").build();
        Field north = Field.builder().id(9L).farmId(1L).identification("Norte").build();
        when(fieldLister.listFields(USER)).thenReturn(List.of(ofAna, ofJoao, north));
        FieldLookupTools tools = new FieldLookupTools(mock(FieldDetailsLister.class), bus, farmResolver, fieldLister,
                fieldResolver);

        tools.listFields("Esperança, produtor Ana Lima", true, context);

        assertThat(events).anyMatch(e -> e.contains("\"value\":\"O que posso ver no \\\"Talhão 1, fazenda Esperança, produtor Ana Lima\\\"?\"")
                || e.contains("\"value\":\"O que posso ver no \\\"Talhão 1"));
        List<String> labels = quotedValues();
        assertThat(labels).hasSize(2);
        assertThat(fieldResolver.resolve(USER, labels.get(0)).field()).isSameAs(ofAna);
        assertThat(fieldResolver.resolve(USER, labels.get(1)).field()).isSameAs(north);
    }
}
