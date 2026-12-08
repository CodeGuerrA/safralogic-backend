package com.safralogic.backend.modules.ai.infrastructure.agent.tools.agronomy;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.TimeUnit;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilSelection;
import com.safralogic.backend.modules.ai.application.service.ChatRetention;

/**
 * Só vale a escolha que a pessoa fez para a conta em andamento: o modelo pode copiar o laudo de um cálculo anterior
 * da conversa, e a calculadora então calcularia sem a pessoa escolher.
 */
class SoilChoiceGuardTest {

    private static final String USER = "kc-dono";
    private static final long FIELD = 3L;

    private final AtomicLong nanos = new AtomicLong();
    private final SoilChoiceGuard guard = new SoilChoiceGuard(nanos::get);

    @Test
    void admit_newRequestWithAReportCopiedFromAnEarlierCalculation_dropsTheReport() {
        SoilSelection admitted = guard.admit(USER, FIELD, "calcule a calagem do Talhão 01",
                new SoilSelection("2", null, "2"));

        assertThat(admitted).isEqualTo(SoilSelection.NONE);
    }

    @Test
    void admit_numberTypedAsTheWholeAnswer_isKept() {
        assertThat(guard.admit(USER, FIELD, " 2 ", new SoilSelection("2", null)))
                .isEqualTo(new SoilSelection("2", null));
    }

    @Test
    void admit_numberThatOnlyAppearsInsideTheFieldName_isDropped() {
        assertThat(guard.admit(USER, FIELD, "calcule a calagem do Talhão 1", new SoilSelection("1", null)))
                .isEqualTo(SoilSelection.NONE);
    }

    @Test
    void admit_reportSentByTheButton_isKeptBecauseTheRequestCarriesIt() {
        String clicked = "Calcular a calagem do talhão \"Talhão 01\" com o laudo "
                + "\"laudo-cerrado-2-camadas.pdf (2º da lista)\"";

        SoilSelection admitted = guard.admit(USER, FIELD, clicked,
                new SoilSelection("laudo-cerrado-2-camadas.pdf (2º da lista)", null));

        assertThat(admitted.report()).isEqualTo("laudo-cerrado-2-camadas.pdf (2º da lista)");
    }

    /**
     * O laço do clique: o botão manda o laudo escrito no pedido, mas o modelo o reescreve ("1", só o nome do arquivo,
     * sem o desempate) ou o omite. O que o botão escreveu é a escolha da pessoa e vale sobre o argumento do modelo.
     */
    @Test
    void admit_buttonRequest_theReportAndLayerWrittenInItWin_overWhatTheModelPassed() {
        String clicked = "Calcular a gessagem do \"Talhão 01\" com o laudo "
                + "\"laudo-cerrado-2-camadas.pdf, lido em 27/08/2026, 10h09\" e a camada \"Camada de 20 a 40 cm\"";

        for (SoilSelection fromModel : List.of(new SoilSelection("1", null), new SoilSelection(
                "laudo-cerrado-2-camadas.pdf", "2"), SoilSelection.NONE)) {
            SoilSelection admitted = guard.admit(USER, FIELD, clicked, fromModel);

            assertThat(admitted.report()).isEqualTo("laudo-cerrado-2-camadas.pdf, lido em 27/08/2026, 10h09");
            assertThat(admitted.layer()).isEqualTo("Camada de 20 a 40 cm");
        }
    }

    /** Texto digitado que só cita um laudo, sem a forma do botão, segue a regra de antes. */
    @Test
    void admit_typedTextWithoutTheButtonForm_keepsTheOldRule() {
        assertThat(guard.admit(USER, FIELD, "quero a gessagem do talhão 01", new SoilSelection("1", null)))
                .isEqualTo(SoilSelection.NONE);
    }

    @Test
    void admit_reportChosenEarlierInTheSameCalculation_staysWhileTheNextQuestionIsAnswered() {
        guard.waitForNextChoice(USER, FIELD, new SoilSelection("1", null));

        SoilSelection admitted = guard.admit(USER, FIELD, "2", new SoilSelection("1", null, "2"));

        assertThat(admitted).isEqualTo(new SoilSelection("1", null, "2"));
    }

    @Test
    void admit_afterTheCalculationIsDone_theEarlierChoiceNoLongerCounts() {
        guard.waitForNextChoice(USER, FIELD, new SoilSelection("1", null));
        guard.finish(USER);

        assertThat(guard.admit(USER, FIELD, "calcule a gessagem", new SoilSelection("1", null)))
                .isEqualTo(SoilSelection.NONE);
    }

    @Test
    void admit_choiceInProgressForAnotherField_doesNotCountForThisOne() {
        guard.waitForNextChoice(USER, 9L, new SoilSelection("1", null));

        assertThat(guard.admit(USER, FIELD, "interprete o solo do talhão 02", new SoilSelection("1", null)))
                .isEqualTo(SoilSelection.NONE);
    }

    @Test
    void admit_choiceInProgressOfAnotherPerson_doesNotCount() {
        guard.waitForNextChoice("kc-outro", FIELD, new SoilSelection("1", null));

        assertThat(guard.admit(USER, FIELD, "calcule a calagem", new SoilSelection("1", null)))
                .isEqualTo(SoilSelection.NONE);
    }

    @Test
    void admit_withoutTheCurrentMessage_keepsNothingNewAndTheCalculatorAsks() {
        assertThat(guard.admit(USER, FIELD, null, new SoilSelection("laudo.pdf", "camada de 0 a 20 cm")))
                .isEqualTo(SoilSelection.NONE);
    }

    @Test
    void admit_choiceLeftWaitingLongerThanTheConversation_noLongerCounts() {
        guard.waitForNextChoice(USER, FIELD, new SoilSelection("1", null));
        nanos.addAndGet(ChatRetention.IDLE.toNanos() + TimeUnit.SECONDS.toNanos(1));

        assertThat(guard.admit(USER, FIELD, "calcule a calagem", new SoilSelection("1", null)))
                .isEqualTo(SoilSelection.NONE);
    }
}
