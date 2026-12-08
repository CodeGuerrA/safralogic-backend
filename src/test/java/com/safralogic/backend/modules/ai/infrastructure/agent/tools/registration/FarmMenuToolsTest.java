package com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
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
import com.safralogic.backend.modules.farm.domain.entity.Farm;

/** O menu da fazenda: sem a fazenda, as fazendas em botões; com ela, o que dá para ver nela, em botões. */
@ExtendWith(MockitoExtension.class)
class FarmMenuToolsTest {

    @Spy
    private ToolCallEventBus toolCallEventBus = new ToolCallEventBus();
    @Mock
    private FarmNameResolver farmNameResolver;

    @InjectMocks
    private FarmMenuTools tools;

    private static ToolContext context() {
        return new ToolContext(ExtractUtils.toolContext("req-1", "kc-dono"));
    }

    @SuppressWarnings("unchecked")
    private List<Choice> shownChoices() {
        ArgumentCaptor<List<Choice>> captor = ArgumentCaptor.forClass(List.class);
        verify(toolCallEventBus).emitChoices(org.mockito.ArgumentMatchers.eq("req-1"), captor.capture());
        return captor.getValue();
    }

    @Test
    void withoutTheFarm_andSeveralFarms_showsTheFarmsAsButtons() {
        when(farmNameResolver.resolve("kc-dono", null)).thenReturn(new FarmNameResolver.Resolution(null,
                "Qual fazenda você quer usar?", List.of("Fazenda Boa Vista", "Esperança")));

        String answer = tools.showFarmMenu(null, context());

        assertThat(answer).isEqualTo("Qual fazenda você quer? Escolha uma das opções.");
        assertThat(shownChoices()).containsExactly(
                new Choice("Fazenda Boa Vista", "O que posso ver na \"Fazenda Boa Vista\"?"),
                new Choice("Esperança", "O que posso ver na fazenda \"Esperança\"?"));
    }

    @Test
    void withTheFarm_showsWhatCanBeSeenThere_eachButtonCarryingTheFarm() {
        Farm farm = Farm.builder().id(3L).name("Fazenda Boa Vista").build();
        when(farmNameResolver.resolve("kc-dono", "boa vista"))
                .thenReturn(new FarmNameResolver.Resolution(farm, null, List.of()));

        String answer = tools.showFarmMenu("boa vista", context());

        assertThat(answer).isEqualTo("O que você quer ver na fazenda Fazenda Boa Vista? Escolha uma das opções.");
        List<Choice> choices = shownChoices();
        assertThat(choices).extracting(Choice::label).containsExactly("Talhões", "Histórico de cálculos", "Operações",
                "Safras", "Visitas técnicas", "Previsão do tempo");
        assertThat(choices.get(0).value()).isEqualTo("Liste os talhões da \"Fazenda Boa Vista\"");
        // O que depende de um talhão pede a escolha do talhão daquela fazenda, em botões (FieldMenuTools).
        assertThat(choices.get(1).value())
                .isEqualTo("Escolha o talhão da \"Fazenda Boa Vista\" para: Histórico de cálculos");
        assertThat(choices.get(2).value())
                .isEqualTo("Escolha o talhão da \"Fazenda Boa Vista\" para: Operações");
    }

    @Test
    void withoutAnyFarm_saysHowToRegister_andShowsNoButtons() {
        when(farmNameResolver.resolve("kc-dono", null)).thenReturn(
                new FarmNameResolver.Resolution(null, "Você não tem nenhuma fazenda cadastrada.", List.of()));

        String answer = tools.showFarmMenu(null, context());

        assertThat(answer).startsWith("Você não tem nenhuma fazenda cadastrada.").contains("Cadastre a fazenda");
        verify(toolCallEventBus, never()).emitChoices(any(), anyList());
    }
}
