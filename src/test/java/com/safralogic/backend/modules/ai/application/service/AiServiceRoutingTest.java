package com.safralogic.backend.modules.ai.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.application.port.AttachmentReader;
import com.safralogic.backend.modules.ai.application.port.IntentClassifier;
import com.safralogic.backend.modules.ai.application.port.Specialist;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Para onde o chat manda a mensagem: cada rota chama o seu especialista e marca o fluxo ativo daquele assunto;
 * o anexo vai direto ao leitor, sem passar pelo classificador. Especialistas são falsos simples; o classificador,
 * o leitor e o estado do fluxo são dublês.
 */
class AiServiceRoutingTest {

    private static final String THINKING = "{\"event\":\"thinking\"}";
    private static final String DONE = "{\"event\":\"done\"}";
    private static final String REFUSAL = "[[FORA_DO_ESCOPO]]";

    /** Especialista falso: rota, fluxo e resposta fixos, e registra quantas vezes foi chamado. */
    private static final class FakeSpecialist implements Specialist {
        private final RouteDecision route;
        private final FlowState flow;
        private final String answer;
        private final List<String> calls = new ArrayList<>();
        private String ownConversationPrefix;

        FakeSpecialist(RouteDecision route, FlowState flow, String answer) {
            this.route = route;
            this.flow = flow;
            this.answer = answer;
        }

        FakeSpecialist withOwnMemory(String prefix) {
            this.ownConversationPrefix = prefix;
            return this;
        }

        @Override
        public String conversationId(String userId) {
            return ownConversationPrefix == null ? userId : ownConversationPrefix + userId;
        }

        @Override
        public RouteDecision route() {
            return route;
        }

        @Override
        public FlowState flow() {
            return flow;
        }

        @Override
        public Flux<String> answer(String message, String userId) {
            calls.add(message + "|" + userId);
            return Flux.just(answer);
        }
    }

    private FlowStateService flowStateService;
    private IntentClassifier classifier;
    private AttachmentReader attachmentReader;
    private RefusalHandback refusalHandback;
    private final List<String> forgotten = new ArrayList<>();
    private FakeSpecialist producer;
    private FakeSpecialist farm;
    private FakeSpecialist field;
    private FakeSpecialist operation;
    private FakeSpecialist soil;
    private FakeSpecialist visit;
    private FakeSpecialist season;
    private FakeSpecialist simpleAgro;
    private AiService service;

    @BeforeEach
    void setUp() {
        flowStateService = mock(FlowStateService.class);
        classifier = mock(IntentClassifier.class);
        attachmentReader = mock(AttachmentReader.class);
        refusalHandback = new RefusalHandback((conversationId, question) -> forgotten.add(conversationId));
        producer = new FakeSpecialist(RouteDecision.PRODUCER, FlowState.REGISTRATION_ACTIVE, "p");
        farm = new FakeSpecialist(RouteDecision.FARM, FlowState.FARM_ACTIVE, "f");
        field = new FakeSpecialist(RouteDecision.FIELD, FlowState.FIELD_ACTIVE, "t");
        operation = new FakeSpecialist(RouteDecision.OPERATION, FlowState.OPERATION_ACTIVE, "o");
        soil = new FakeSpecialist(RouteDecision.SOIL_ANALYSIS, FlowState.SOIL_ANALYSIS_ACTIVE, "s");
        visit = new FakeSpecialist(RouteDecision.VISIT, FlowState.VISIT_ACTIVE, "v");
        season = new FakeSpecialist(RouteDecision.SEASON_RESULT, FlowState.SEASON_ACTIVE, "z");
        simpleAgro = new FakeSpecialist(RouteDecision.SIMPLE_AGRO, FlowState.SIMPLE_AGRO_ACTIVE, "a");
        service = newService(producer, farm, field, operation, soil, visit, season, simpleAgro);
    }

    private AiService newService(Specialist... specialists) {
        return AiServiceFixtures.aiService(attachmentReader, flowStateService, classifier, refusalHandback,
                AiServiceTest.idleSuspendedTasks(), List.of(specialists));
    }

    private List<String> send(RouteDecision decision, FlowState current) {
        when(flowStateService.getFlow("u1")).thenReturn(current);
        when(classifier.classify("msg", current, FlowState.NONE, null)).thenReturn(Mono.just(decision));
        return service.sendMessage("msg", null, null, "u1").collectList().block();
    }

    @Test
    void sendMessage_producerRoute_answersWithTheProducerAndMarksTheRegistrationFlow() {
        assertThat(send(RouteDecision.PRODUCER, FlowState.NONE)).containsExactly(THINKING, "p", DONE);

        verify(flowStateService).setFlow("u1", FlowState.REGISTRATION_ACTIVE);
        assertThat(producer.calls).containsExactly("msg|u1");
    }

    @Test
    void sendMessage_visitRoute_answersWithTheVisitAndMarksTheVisitFlow() {
        assertThat(send(RouteDecision.VISIT, FlowState.NONE)).containsExactly(THINKING, "v", DONE);

        verify(flowStateService).setFlow("u1", FlowState.VISIT_ACTIVE);
        assertThat(visit.calls).containsExactly("msg|u1");
    }

    @Test
    void sendMessage_seasonResultRoute_answersWithTheSeasonAndMarksTheSeasonFlow() {
        assertThat(send(RouteDecision.SEASON_RESULT, FlowState.NONE)).containsExactly(THINKING, "z", DONE);

        verify(flowStateService).setFlow("u1", FlowState.SEASON_ACTIVE);
        assertThat(season.calls).containsExactly("msg|u1");
    }

    @Test
    void sendMessage_farmRoute_answersWithTheFarmAndMarksTheFarmFlow() {
        assertThat(send(RouteDecision.FARM, FlowState.NONE)).containsExactly(THINKING, "f", DONE);

        verify(flowStateService).setFlow("u1", FlowState.FARM_ACTIVE);
        assertThat(farm.calls).containsExactly("msg|u1");
    }

    @Test
    void sendMessage_fieldRoute_answersWithTheFieldAndMarksTheFieldFlow() {
        assertThat(send(RouteDecision.FIELD, FlowState.NONE)).containsExactly(THINKING, "t", DONE);

        verify(flowStateService).setFlow("u1", FlowState.FIELD_ACTIVE);
        assertThat(field.calls).containsExactly("msg|u1");
    }

    @Test
    void sendMessage_operationRoute_answersWithTheOperationAndMarksTheOperationFlow() {
        assertThat(send(RouteDecision.OPERATION, FlowState.NONE)).containsExactly(THINKING, "o", DONE);

        verify(flowStateService).setFlow("u1", FlowState.OPERATION_ACTIVE);
        assertThat(operation.calls).containsExactly("msg|u1");
    }

    @Test
    void sendMessage_soilAnalysisRoute_answersWithTheSoilAndMarksTheSoilFlow() {
        assertThat(send(RouteDecision.SOIL_ANALYSIS, FlowState.NONE)).containsExactly(THINKING, "s", DONE);

        verify(flowStateService).setFlow("u1", FlowState.SOIL_ANALYSIS_ACTIVE);
        assertThat(soil.calls).containsExactly("msg|u1");
    }

    @Test
    void sendMessage_simpleAgroRoute_answersWithTheGeneralAssistantAndMarksItsFlow() {
        assertThat(send(RouteDecision.SIMPLE_AGRO, FlowState.NONE)).containsExactly(THINKING, "a", DONE);

        verify(flowStateService).setFlow("u1", FlowState.SIMPLE_AGRO_ACTIVE);
        assertThat(simpleAgro.calls).containsExactly("msg|u1");
    }

    @Test
    void sendMessage_activeFlow_isPassedToTheClassifier() {
        send(RouteDecision.SIMPLE_AGRO, FlowState.FARM_ACTIVE);

        verify(classifier).classify("msg", FlowState.FARM_ACTIVE, FlowState.NONE, null);
    }

    @Test
    void sendMessage_attachment_goesStraightToTheReaderWithoutTheClassifierOrAFlow() {
        when(attachmentReader.read("QUJD", "application/pdf")).thenReturn(Flux.just("tabela"));

        List<String> out = service.sendMessage("msg", "QUJD", "application/pdf", "u1").collectList().block();

        assertThat(out).containsExactly("tabela", DONE);
        verifyNoInteractions(classifier, flowStateService);
    }

    @Test
    void sendMessage_emptyAttachment_isTreatedAsAPlainMessage() {
        when(flowStateService.getFlow("u1")).thenReturn(FlowState.NONE);
        when(classifier.classify(any(), any(), any(), any())).thenReturn(Mono.just(RouteDecision.SIMPLE_AGRO));

        List<String> out = service.sendMessage("msg", "", "application/pdf", "u1").collectList().block();

        assertThat(out).containsExactly(THINKING, "a", DONE);
        verifyNoInteractions(attachmentReader);
    }

    // ---------- repasse depois da recusa de escopo

    @Test
    void sendMessage_specialistRefuses_flowEndsAndTheClassifierPicksAnother_withoutTheMarkerOnScreen() {
        FakeSpecialist refusing = new FakeSpecialist(RouteDecision.VISIT, FlowState.VISIT_ACTIVE, REFUSAL);
        service = newService(producer, farm, field, operation, soil, refusing, season, simpleAgro);
        when(classifier.classify("msg", FlowState.NONE, FlowState.NONE, RouteDecision.VISIT))
                .thenReturn(Mono.just(RouteDecision.OPERATION));

        assertThat(send(RouteDecision.VISIT, FlowState.VISIT_ACTIVE)).containsExactly(THINKING, "o", DONE);

        verify(flowStateService).clearFlow("u1");
        verify(flowStateService).setFlow("u1", FlowState.OPERATION_ACTIVE);
    }

    @Test
    void sendMessage_partialAnswerThenTheNextAlsoAnswersItsPartAndHandsBack_chainStopsWithoutTheGeneralAssistant() {
        FakeSpecialist farmPart = new FakeSpecialist(RouteDecision.FARM, FlowState.FARM_ACTIVE, "Suas fazendas." + REFUSAL);
        FakeSpecialist operationPart = new FakeSpecialist(RouteDecision.OPERATION, FlowState.OPERATION_ACTIVE,
                "Sua agenda." + REFUSAL);
        service = newService(producer, farmPart, field, operationPart, soil, visit, season, simpleAgro);
        when(classifier.classify("msg", FlowState.NONE, FlowState.NONE, RouteDecision.FARM))
                .thenReturn(Mono.just(RouteDecision.OPERATION));

        String screen = String.join("", send(RouteDecision.FARM, FlowState.NONE));

        assertThat(screen).contains("Suas fazendas.").contains("Sua agenda.").doesNotContain("[[FORA");
        assertThat(simpleAgro.calls).isEmpty();
    }

    /**
     * 07/12: "queria ver o clima de chuva como eu faço?" saiu respondido duas vezes. O primeiro especialista
     * respondeu tudo e fechou com a marca; o segundo recebia a pergunta crua e respondia de novo. Agora a recusa do
     * segundo, depois de uma resposta já na tela, quer dizer "não falta nada meu": nada mais aparece.
     */
    @Test
    void sendMessage_partialAnswerThenTheNextRefusesWithoutText_addsNothingToWhatIsOnScreen() {
        FakeSpecialist farmPart = new FakeSpecialist(RouteDecision.FARM, FlowState.FARM_ACTIVE, "Suas fazendas." + REFUSAL);
        FakeSpecialist refusingOperation = new FakeSpecialist(RouteDecision.OPERATION, FlowState.OPERATION_ACTIVE,
                REFUSAL);
        service = newService(producer, farmPart, field, refusingOperation, soil, visit, season, simpleAgro);
        when(classifier.classify("msg", FlowState.NONE, FlowState.NONE, RouteDecision.FARM))
                .thenReturn(Mono.just(RouteDecision.OPERATION));

        String screen = String.join("", send(RouteDecision.FARM, FlowState.NONE));

        assertThat(screen).isEqualTo(THINKING + "Suas fazendas." + DONE);
        assertThat(simpleAgro.calls).isEmpty();
    }

    /** Quem assume sabe o que já está na tela e responde só o que falta; o classificador decide pela pergunta crua. */
    @Test
    void sendMessage_partialAnswer_theNextSpecialistReceivesWhatWasAlreadyShownAndMustNotRepeatIt() {
        FakeSpecialist operationHelp = new FakeSpecialist(RouteDecision.OPERATION, FlowState.OPERATION_ACTIVE,
                "Para ver a chuva, abra Previsão do tempo." + REFUSAL);
        service = newService(producer, farm, field, operationHelp, soil, visit, season, simpleAgro);
        when(classifier.classify("msg", FlowState.NONE, FlowState.NONE, RouteDecision.OPERATION))
                .thenReturn(Mono.just(RouteDecision.SIMPLE_AGRO));

        send(RouteDecision.OPERATION, FlowState.NONE);

        assertThat(operationHelp.calls).containsExactly("msg|u1");
        assertThat(simpleAgro.calls).hasSize(1);
        assertThat(simpleAgro.calls.get(0)).startsWith("msg\n\n")
                .contains("Para ver a chuva, abra Previsão do tempo.")
                .contains("Never repeat")
                .contains(REFUSAL)
                .endsWith("|u1");
    }

    @Test
    void sendMessage_nothingShownThenTheNextRefusesWithoutText_generalAssistantStillAnswers() {
        FakeSpecialist refusingFarm = new FakeSpecialist(RouteDecision.FARM, FlowState.FARM_ACTIVE, REFUSAL);
        FakeSpecialist refusingOperation = new FakeSpecialist(RouteDecision.OPERATION, FlowState.OPERATION_ACTIVE,
                REFUSAL);
        service = newService(producer, refusingFarm, field, refusingOperation, soil, visit, season, simpleAgro);
        when(classifier.classify("msg", FlowState.NONE, FlowState.NONE, RouteDecision.FARM))
                .thenReturn(Mono.just(RouteDecision.OPERATION));

        send(RouteDecision.FARM, FlowState.NONE);

        assertThat(simpleAgro.calls).hasSize(1);
    }

    @Test
    void sendMessage_secondSpecialistAlsoRefuses_generalAssistantAnswersWithNoThirdRound() {
        FakeSpecialist refusingVisit = new FakeSpecialist(RouteDecision.VISIT, FlowState.VISIT_ACTIVE, REFUSAL);
        FakeSpecialist refusingOperation = new FakeSpecialist(RouteDecision.OPERATION, FlowState.OPERATION_ACTIVE,
                REFUSAL);
        service = newService(producer, farm, field, refusingOperation, soil, refusingVisit, season, simpleAgro);
        when(classifier.classify("msg", FlowState.NONE, FlowState.NONE, RouteDecision.VISIT))
                .thenReturn(Mono.just(RouteDecision.OPERATION));

        assertThat(send(RouteDecision.VISIT, FlowState.NONE)).containsExactly(THINKING, "a", DONE);

        verify(classifier, times(1)).classify("msg", FlowState.NONE, FlowState.NONE, RouteDecision.VISIT);
        verify(classifier, never()).classify("msg", FlowState.NONE, FlowState.NONE, RouteDecision.OPERATION);
        verify(flowStateService).setFlow("u1", FlowState.SIMPLE_AGRO_ACTIVE);
    }

    @Test
    void sendMessage_classifierInsistsOnTheRefusedRoute_goesToTheGeneralAssistant() {
        FakeSpecialist refusing = new FakeSpecialist(RouteDecision.VISIT, FlowState.VISIT_ACTIVE, REFUSAL);
        service = newService(producer, farm, field, operation, soil, refusing, season, simpleAgro);
        when(classifier.classify("msg", FlowState.NONE, FlowState.NONE, RouteDecision.VISIT))
                .thenReturn(Mono.just(RouteDecision.VISIT));

        assertThat(send(RouteDecision.VISIT, FlowState.NONE)).containsExactly(THINKING, "a", DONE);

        assertThat(refusing.calls).hasSize(1);
        verify(flowStateService).setFlow("u1", FlowState.SIMPLE_AGRO_ACTIVE);
    }

    @Test
    void sendMessage_specialistWithItsOwnMemoryRefuses_theRefusalIsForgottenInItsOwnConversation() {
        FakeSpecialist refusingGeneral = new FakeSpecialist(RouteDecision.SIMPLE_AGRO, FlowState.SIMPLE_AGRO_ACTIVE,
                REFUSAL).withOwnMemory("SIMPLE_AGRO_");
        service = newService(producer, farm, field, operation, soil, visit, season, refusingGeneral);
        when(classifier.classify("msg", FlowState.NONE, FlowState.NONE, RouteDecision.SIMPLE_AGRO))
                .thenReturn(Mono.just(RouteDecision.VISIT));

        assertThat(send(RouteDecision.SIMPLE_AGRO, FlowState.NONE)).containsExactly(THINKING, "v", DONE);

        assertThat(forgotten).containsExactly("SIMPLE_AGRO_u1");
    }

    @Test
    void sendMessage_generalAssistantRefusesAndTheClassifierInsists_itIsNotCalledAgain() {
        FakeSpecialist refusingGeneral = new FakeSpecialist(RouteDecision.SIMPLE_AGRO, FlowState.SIMPLE_AGRO_ACTIVE,
                REFUSAL);
        service = newService(producer, farm, field, operation, soil, visit, season, refusingGeneral);
        when(classifier.classify("msg", FlowState.NONE, FlowState.NONE, RouteDecision.SIMPLE_AGRO))
                .thenReturn(Mono.just(RouteDecision.SIMPLE_AGRO));

        assertThat(send(RouteDecision.SIMPLE_AGRO, FlowState.NONE))
                .containsExactly(THINKING, SpecialistDispatcher.NOBODY_ANSWERS, DONE);

        assertThat(refusingGeneral.calls).hasSize(1);
    }

    @Test
    void sendMessage_everyoneRefusesUpToTheGeneralAssistant_eachIsCalledOnceAndAFixedSentenceAnswers() {
        FakeSpecialist refusingVisit = new FakeSpecialist(RouteDecision.VISIT, FlowState.VISIT_ACTIVE, REFUSAL);
        FakeSpecialist refusingOperation = new FakeSpecialist(RouteDecision.OPERATION, FlowState.OPERATION_ACTIVE,
                REFUSAL);
        FakeSpecialist refusingGeneral = new FakeSpecialist(RouteDecision.SIMPLE_AGRO, FlowState.SIMPLE_AGRO_ACTIVE,
                REFUSAL);
        service = newService(producer, farm, field, refusingOperation, soil, refusingVisit, season, refusingGeneral);
        when(classifier.classify("msg", FlowState.NONE, FlowState.NONE, RouteDecision.VISIT))
                .thenReturn(Mono.just(RouteDecision.OPERATION));

        assertThat(send(RouteDecision.VISIT, FlowState.NONE))
                .containsExactly(THINKING, SpecialistDispatcher.NOBODY_ANSWERS, DONE);

        assertThat(refusingVisit.calls).hasSize(1);
        assertThat(refusingOperation.calls).hasSize(1);
        assertThat(refusingGeneral.calls).hasSize(1);
    }

    // ---------- montagem do mapa de especialistas

    @Test
    void constructor_twoSpecialistsWithTheSameRoute_failsAtStartup() {
        FakeSpecialist duplicate = new FakeSpecialist(RouteDecision.FARM, FlowState.FARM_ACTIVE, "outro");

        assertThatThrownBy(() -> newService(farm, duplicate, simpleAgro))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FARM");
    }

    @Test
    void constructor_withoutTheSimpleAgroSpecialist_failsAtStartup() {
        assertThatThrownBy(() -> newService(producer, farm))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SIMPLE_AGRO");
    }
}
