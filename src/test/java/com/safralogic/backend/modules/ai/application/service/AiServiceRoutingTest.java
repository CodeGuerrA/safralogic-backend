package com.safralogic.backend.modules.ai.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.ai.infrastructure.agent.worker.agronomy.SimpleAgroWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.core.OcrWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.core.RouterWorker;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.OperationWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.SoilAnalysisWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration.FarmWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration.FieldWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration.ProducerWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.season.SeasonWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.visit.VisitWorker;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Para onde o chat manda a mensagem: cada rota chama o seu worker e marca o fluxo ativo daquele assunto;
 * o anexo vai direto para o OCR, sem passar pelo roteador. Todos os workers são dublês.
 */
@ExtendWith(MockitoExtension.class)
class AiServiceRoutingTest {

    private static final String THINKING = "{\"event\":\"thinking\"}";
    private static final String DONE = "{\"event\":\"done\"}";

    @Mock
    private OcrWorker ocrWorker;
    @Mock
    private FlowStateService flowStateService;
    @Mock
    private RouterWorker routerWorker;
    @Mock
    private ProducerWorker producerWorker;
    @Mock
    private FarmWorker farmWorker;
    @Mock
    private FieldWorker fieldWorker;
    @Mock
    private OperationWorker operationWorker;
    @Mock
    private SoilAnalysisWorker soilAnalysisWorker;
    @Mock
    private VisitWorker visitWorker;
    @Mock
    private SeasonWorker seasonWorker;
    @Mock
    private SimpleAgroWorker simpleAgroWorker;

    @InjectMocks
    private AiService service;

    private List<String> send(RouteDecision decision, FlowState current) {
        when(flowStateService.getFlow("u1")).thenReturn(current);
        when(routerWorker.classifyIntent("msg", current)).thenReturn(Mono.just(decision));
        return service.sendMessage("msg", null, null, "u1").collectList().block();
    }

    @Test
    void producer_goesToTheProducerWorker_andMarksTheRegistrationFlow() {
        when(producerWorker.guide("msg", "u1")).thenReturn(Flux.just("p"));

        assertThat(send(RouteDecision.PRODUCER, FlowState.NONE)).containsExactly(THINKING, "p", DONE);

        verify(flowStateService).setFlow("u1", FlowState.REGISTRATION_ACTIVE);
    }

    @Test
    void visit_goesToTheVisitWorker_andMarksTheVisitFlow() {
        when(visitWorker.query("msg", "u1")).thenReturn(Flux.just("v"));

        assertThat(send(RouteDecision.VISIT, FlowState.NONE)).containsExactly(THINKING, "v", DONE);

        verify(flowStateService).setFlow("u1", FlowState.VISIT_ACTIVE);
    }

    @Test
    void seasonResult_goesToTheSeasonWorker_andMarksTheSeasonFlow() {
        when(seasonWorker.query("msg", "u1")).thenReturn(Flux.just("s"));

        assertThat(send(RouteDecision.SEASON_RESULT, FlowState.NONE)).containsExactly(THINKING, "s", DONE);

        verify(flowStateService).setFlow("u1", FlowState.SEASON_ACTIVE);
    }

    @Test
    void farm_goesToTheFarmWorker_andMarksTheFarmFlow() {
        when(farmWorker.guide("msg", "u1")).thenReturn(Flux.just("f"));

        assertThat(send(RouteDecision.FARM, FlowState.NONE)).containsExactly(THINKING, "f", DONE);

        verify(flowStateService).setFlow("u1", FlowState.FARM_ACTIVE);
    }

    @Test
    void field_goesToTheFieldWorker_andMarksTheFieldFlow() {
        when(fieldWorker.guide("msg", "u1")).thenReturn(Flux.just("t"));

        assertThat(send(RouteDecision.FIELD, FlowState.NONE)).containsExactly(THINKING, "t", DONE);

        verify(flowStateService).setFlow("u1", FlowState.FIELD_ACTIVE);
    }

    @Test
    void operation_goesToTheOperationWorker_andMarksTheOperationFlow() {
        when(operationWorker.query("msg", "u1")).thenReturn(Flux.just("o"));

        assertThat(send(RouteDecision.OPERATION, FlowState.NONE)).containsExactly(THINKING, "o", DONE);

        verify(flowStateService).setFlow("u1", FlowState.OPERATION_ACTIVE);
    }

    @Test
    void soilAnalysis_goesToTheSoilAnalysisWorker_andMarksTheSoilFlow() {
        when(soilAnalysisWorker.query("msg", "u1")).thenReturn(Flux.just("s"));

        assertThat(send(RouteDecision.SOIL_ANALYSIS, FlowState.NONE)).containsExactly(THINKING, "s", DONE);

        verify(flowStateService).setFlow("u1", FlowState.SOIL_ANALYSIS_ACTIVE);
    }

    @Test
    void simpleAgro_goesToTheSimpleAgroWorker_andMarksTheSimpleAgroFlow() {
        when(simpleAgroWorker.query("msg", "u1")).thenReturn(Flux.just("a"));

        assertThat(send(RouteDecision.SIMPLE_AGRO, FlowState.NONE)).containsExactly(THINKING, "a", DONE);

        verify(flowStateService).setFlow("u1", FlowState.SIMPLE_AGRO_ACTIVE);
    }

    @Test
    void theRouterReceivesTheCurrentFlow() {
        when(simpleAgroWorker.query("msg", "u1")).thenReturn(Flux.just("a"));

        send(RouteDecision.SIMPLE_AGRO, FlowState.FARM_ACTIVE);

        verify(routerWorker).classifyIntent("msg", FlowState.FARM_ACTIVE);
    }

    @Test
    void attachment_goesStraightToTheOcr_withoutTheRouterOrAFlow() {
        when(ocrWorker.extractTextStream("QUJD", "application/pdf")).thenReturn(Flux.just("tabela"));

        List<String> out = service.sendMessage("msg", "QUJD", "application/pdf", "u1").collectList().block();

        assertThat(out).containsExactly("tabela", DONE);
        verifyNoInteractions(routerWorker, flowStateService);
    }

    @Test
    void emptyAttachment_isTreatedAsAPlainMessage() {
        when(flowStateService.getFlow("u1")).thenReturn(FlowState.NONE);
        when(routerWorker.classifyIntent(any(), any())).thenReturn(Mono.just(RouteDecision.SIMPLE_AGRO));
        when(simpleAgroWorker.query("msg", "u1")).thenReturn(Flux.just("a"));

        List<String> out = service.sendMessage("msg", "", "application/pdf", "u1").collectList().block();

        assertThat(out).containsExactly(THINKING, "a", DONE);
        verifyNoInteractions(ocrWorker);
    }
}
