package com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.model.ToolContext;

import com.safralogic.backend.modules.ai.infrastructure.agent.event.Choice;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.FieldLister;
import com.safralogic.backend.modules.field.domain.entity.Field;

/** O menu do talhão: sem o talhão, os talhões em botões; com ele, o que dá para ver nele, em botões. */
@ExtendWith(MockitoExtension.class)
class FieldMenuToolsTest {

    @Spy
    private ToolCallEventBus toolCallEventBus = new ToolCallEventBus();
    @Mock
    private FieldNameResolver fieldNameResolver;
    @Mock
    private FarmNameResolver farmNameResolver;
    @Mock
    private FieldLister fieldLister;

    @InjectMocks
    private FieldMenuTools tools;

    private static ToolContext context() {
        return new ToolContext(ExtractUtils.toolContext("req-1", "kc-dono"));
    }

    @SuppressWarnings("unchecked")
    private List<Choice> shownChoices() {
        ArgumentCaptor<List<Choice>> captor = ArgumentCaptor.forClass(List.class);
        verify(toolCallEventBus).emitChoices(eq("req-1"), captor.capture());
        return captor.getValue();
    }

    @Test
    void withoutTheField_andSeveralFields_showsTheFieldsAsButtons() {
        when(fieldNameResolver.resolve("kc-dono", null)).thenReturn(new FieldNameResolver.Resolution(null,
                "Qual talhão você quer usar?", List.of("Talhão 1, fazenda Boa Vista", "Talhão 1, fazenda Esperança")));

        String answer = tools.showFieldMenu(null, null, null, context());

        assertThat(answer).isEqualTo("Qual talhão você quer? Escolha uma das opções.");
        assertThat(shownChoices()).extracting(Choice::value).containsExactly(
                "O que posso ver no \"Talhão 1, fazenda Boa Vista\"?",
                "O que posso ver no \"Talhão 1, fazenda Esperança\"?");
    }

    @Test
    void withTheField_showsWhatCanBeSeenThere_eachButtonCarryingTheLabelTheResolverAcceptsBack() {
        Field field = Field.builder().id(7L).farmId(3L).identification("Talhão 01").build();
        when(fieldNameResolver.resolve("kc-dono", "talhao 01"))
                .thenReturn(new FieldNameResolver.Resolution(field, null, List.of()));
        when(fieldNameResolver.labelOf("kc-dono", field)).thenReturn("Talhão 01");

        String answer = tools.showFieldMenu("talhao 01", null, null, context());

        assertThat(answer).isEqualTo("O que você quer ver no talhão Talhão 01? Escolha uma das opções.");
        List<Choice> choices = shownChoices();
        assertThat(choices).extracting(Choice::label).containsExactly("Operações", "Histórico de cálculos",
                "Safras", "Visitas técnicas", "Laudos de solo", "Janela de plantio");
        assertThat(choices).extracting(Choice::value).allMatch(value -> value.contains("do \"Talhão 01\""));
        assertThat(choices.get(0).value()).isEqualTo("Liste as operações do \"Talhão 01\"");
    }

    @Test
    void withoutAnyField_saysHowToRegister_andShowsNoButtons() {
        when(fieldNameResolver.resolve("kc-dono", null)).thenReturn(
                new FieldNameResolver.Resolution(null, "Você não tem nenhum talhão cadastrado.", List.of()));

        String answer = tools.showFieldMenu(null, null, null, context());

        assertThat(answer).startsWith("Você não tem nenhum talhão cadastrado.").contains("Cadastre o talhão");
        verify(toolCallEventBus, never()).emitChoices(any(), anyList());
    }

    @Test
    void fieldNotFound_saysSo_andShowsNoButtons() {
        when(fieldNameResolver.resolve("kc-dono", "Pivô")).thenReturn(
                new FieldNameResolver.Resolution(null, "Talhão \"Pivô\" não encontrado.", List.of()));

        String answer = tools.showFieldMenu("Pivô", null, null, context());

        assertThat(answer).startsWith("Talhão \"Pivô\" não encontrado.");
        verify(toolCallEventBus, never()).emitChoices(any(), anyList());
    }

    /** Do menu da fazenda: "Operações" mostra só os talhões daquela fazenda, e cada botão já pede as operações dele. */
    @Test
    void fromTheFarmMenu_withATopic_showsOnlyThatFarmsFields_eachButtonAskingForTheTopic() {
        Farm boaVista = Farm.builder().id(3L).name("Fazenda Boa Vista").build();
        Field one = Field.builder().id(7L).farmId(3L).identification("Talhão 01").build();
        Field other = Field.builder().id(8L).farmId(9L).identification("Talhão Sede").build();
        when(farmNameResolver.resolve("kc-dono", "Fazenda Boa Vista"))
                .thenReturn(new FarmNameResolver.Resolution(boaVista, null, List.of()));
        when(fieldLister.listFields("kc-dono")).thenReturn(List.of(one, other));
        when(fieldNameResolver.labelOf("kc-dono", one)).thenReturn("Talhão 01");

        String answer = tools.showFieldMenu(null, "Fazenda Boa Vista", "Operações", context());

        assertThat(answer).isEqualTo("Qual talhão da fazenda Fazenda Boa Vista? Escolha uma das opções.");
        assertThat(shownChoices()).extracting(Choice::value).containsExactly("Liste as operações do \"Talhão 01\"");
    }

    @Test
    void fromTheFarmMenu_withoutATopic_eachFieldButtonOpensTheFieldMenu() {
        Farm boaVista = Farm.builder().id(3L).name("Fazenda Boa Vista").build();
        Field one = Field.builder().id(7L).farmId(3L).identification("Talhão 01").build();
        when(farmNameResolver.resolve("kc-dono", "Fazenda Boa Vista"))
                .thenReturn(new FarmNameResolver.Resolution(boaVista, null, List.of()));
        when(fieldLister.listFields("kc-dono")).thenReturn(List.of(one));
        when(fieldNameResolver.labelOf("kc-dono", one)).thenReturn("Talhão 01");

        tools.showFieldMenu(null, "Fazenda Boa Vista", null, context());

        assertThat(shownChoices()).extracting(Choice::value).containsExactly("O que posso ver no \"Talhão 01\"?");
    }

    @Test
    void fromTheFarmMenu_farmWithoutFields_saysSo_andShowsNoButtons() {
        Farm boaVista = Farm.builder().id(3L).name("Fazenda Boa Vista").build();
        when(farmNameResolver.resolve("kc-dono", "Fazenda Boa Vista"))
                .thenReturn(new FarmNameResolver.Resolution(boaVista, null, List.of()));
        when(fieldLister.listFields("kc-dono")).thenReturn(List.of());

        String answer = tools.showFieldMenu(null, "Fazenda Boa Vista", "Operações", context());

        assertThat(answer).startsWith("A fazenda Fazenda Boa Vista ainda não tem talhão cadastrado.");
        verify(toolCallEventBus, never()).emitChoices(any(), anyList());
    }
}
