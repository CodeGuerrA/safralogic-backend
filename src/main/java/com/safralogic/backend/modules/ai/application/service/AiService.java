package com.safralogic.backend.modules.ai.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.ai.application.exception.UserFacingError;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ModelText;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.agronomy.SimpleAgroWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.core.OcrWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.core.RouterWorker;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.OperationWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.SoilAnalysisWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration.FarmWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration.FieldWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.registration.ProducerWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.season.SeasonWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.visit.VisitWorker;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiService {

    private final OcrWorker ocrWorker;
    private final FlowStateService flowStateService;
    private final RouterWorker routerWorker;
    private final ProducerWorker producerWorker;
    private final FarmWorker farmWorker;
    private final FieldWorker fieldWorker;
    private final OperationWorker operationWorker;
    private final SoilAnalysisWorker soilAnalysisWorker;
    private final VisitWorker visitWorker;
    private final SeasonWorker seasonWorker;
    private final SimpleAgroWorker simpleAgroWorker;

    public Flux<String> sendMessage(String message, String fileBase64, String mimeType, String userId) {
        if (fileBase64 != null && !fileBase64.isEmpty()) {
            return ModelText.safe(ocrWorker.extractTextStream(fileBase64, mimeType))
                    .onErrorResume(e -> Flux.just(UserFacingError.of("Erro ao processar o anexo", e)))
                    .concatWith(Flux.just("{\"event\":\"done\"}"));
        }

        return classifyAndRoute(message, userId)
                .concatWith(Flux.just("{\"event\":\"done\"}"));
    }

    private Flux<String> classifyAndRoute(String message, String userId) {
        FlowState currentFlow = flowStateService.getFlow(userId);
        return Flux.concat(
                Flux.just("{\"event\":\"thinking\"}"),
                routerWorker.classifyIntent(message, currentFlow)
                        // Sem o texto da mensagem: ela pode trazer CPF/CNPJ do cadastro de produtor.
                        .doOnNext(decision -> log.debug("AI router: flow={} decision={}", currentFlow, decision))
                        .flatMapMany(decision -> switch (decision) {
                            case PRODUCER -> {
                                flowStateService.setFlow(userId, FlowState.REGISTRATION_ACTIVE);
                                yield producerWorker.guide(message, userId);
                            }
                            case FARM -> {
                                flowStateService.setFlow(userId, FlowState.FARM_ACTIVE);
                                yield farmWorker.guide(message, userId);
                            }
                            case FIELD -> {
                                flowStateService.setFlow(userId, FlowState.FIELD_ACTIVE);
                                yield fieldWorker.guide(message, userId);
                            }
                            case OPERATION -> {
                                flowStateService.setFlow(userId, FlowState.OPERATION_ACTIVE);
                                yield operationWorker.query(message, userId);
                            }
                            case SOIL_ANALYSIS -> {
                                flowStateService.setFlow(userId, FlowState.SOIL_ANALYSIS_ACTIVE);
                                yield soilAnalysisWorker.query(message, userId);
                            }
                            case VISIT -> {
                                flowStateService.setFlow(userId, FlowState.VISIT_ACTIVE);
                                yield visitWorker.query(message, userId);
                            }
                            case SEASON_RESULT -> {
                                flowStateService.setFlow(userId, FlowState.SEASON_ACTIVE);
                                yield seasonWorker.query(message, userId);
                            }
                            case SIMPLE_AGRO -> {
                                flowStateService.setFlow(userId, FlowState.SIMPLE_AGRO_ACTIVE);
                                yield simpleAgroWorker.query(message, userId);
                            }
                            default -> {
                                flowStateService.setFlow(userId, FlowState.SIMPLE_AGRO_ACTIVE);
                                yield simpleAgroWorker.query(message, userId);
                            }
                        }));
    }
}
