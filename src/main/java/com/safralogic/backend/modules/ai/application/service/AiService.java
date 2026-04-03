package com.safralogic.backend.modules.ai.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.ai.application.worker.agronomy.ConsultancyWorker;
import com.safralogic.backend.modules.ai.application.worker.agronomy.SimpleAgroWorker;
import com.safralogic.backend.modules.ai.application.worker.core.OcrWorker;
import com.safralogic.backend.modules.ai.application.worker.core.RouterWorker;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.operation.OperationWorker;
import com.safralogic.backend.modules.ai.application.worker.operation.SoilAnalysisWorker;
import com.safralogic.backend.modules.ai.application.worker.registration.FarmWorker;
import com.safralogic.backend.modules.ai.application.worker.registration.FieldWorker;
import com.safralogic.backend.modules.ai.application.worker.registration.ProducerWorker;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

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
    private final ConsultancyWorker consultancyWorker;
    private final SimpleAgroWorker simpleAgroWorker;

    public Flux<String> sendMessage(String message, String fileBase64, String mimeType, String userId) {
        if (fileBase64 != null && !fileBase64.isEmpty()) {
            return ocrWorker.extractTextStream(fileBase64, mimeType, message)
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
                        .doOnNext(decision -> System.out
                                .println("DEBUG AI: Decision for '" + message + "' (Flow: " + currentFlow + ") is "
                                        + decision))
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
                            case SIMPLE_AGRO -> {
                                flowStateService.setFlow(userId, FlowState.SIMPLE_AGRO_ACTIVE);
                                yield simpleAgroWorker.query(message, userId);
                            }
                            case CONSULTANCY -> {
                                flowStateService.setFlow(userId, FlowState.CONSULTANCY_ACTIVE);
                                yield consultancyWorker.query(message, userId);
                            }
                            default -> {
                                flowStateService.setFlow(userId, FlowState.CONSULTANCY_ACTIVE);
                                yield consultancyWorker.query(message, userId);
                            }
                        }));
    }
}
