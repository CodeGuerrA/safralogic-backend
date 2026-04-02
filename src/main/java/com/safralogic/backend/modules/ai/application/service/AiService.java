package com.safralogic.backend.modules.ai.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.ai.application.worker.*;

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
    private final OrchestratorWorker orchestratorWorker;
    private final AgroTermosWorker agroTermosWorker;
    private final AgrofitWorker agrofitWorker;
    private final RespondeAgroWorker respondeAgroWorker;

    public Flux<String> sendMessage(String message, String fileBase64, String mimeType, String userId) {
        if (fileBase64 != null && !fileBase64.isEmpty()) {
            return ocrWorker.extractTextStream(fileBase64, mimeType, message)
                    .concatWith(Flux.just("{\"event\":\"done\"}"));
        }

        Flux<String> response = switch (flowStateService.getFlow(userId)) {
            case REGISTRATION_ACTIVE -> producerWorker.guide(message, userId);
            case FARM_CREATION_ACTIVE -> farmWorker.guide(message, userId);
            case FIELD_CREATION_ACTIVE -> fieldWorker.guide(message, userId);
            default -> classifyAndRoute(message, userId);
        };

        return response.concatWith(Flux.just("{\"event\":\"done\"}"));
    }

    private Flux<String> classifyAndRoute(String message, String userId) {
        return Flux.concat(
                Flux.just("{\"event\":\"thinking\"}"),
                routerWorker.classifyIntent(message)
                        .doOnNext(decision -> System.out
                                .println("DEBUG AI: Decision for '" + message + "' is " + decision))
                        .flatMapMany(decision -> switch (decision) {
                            case PRODUCER_REGISTRATION -> {
                                flowStateService.setFlow(userId, FlowState.REGISTRATION_ACTIVE);
                                yield producerWorker.guide(message, userId);
                            }
                            case FARM_CREATION -> {
                                flowStateService.setFlow(userId, FlowState.FARM_CREATION_ACTIVE);
                                yield farmWorker.guide(message, userId);
                            }
                            case FIELD_CREATION -> {
                                flowStateService.setFlow(userId, FlowState.FIELD_CREATION_ACTIVE);
                                yield fieldWorker.guide(message, userId);
                            }
                            case OPERATION_QUERY, OPERATION_CREATION ->
                                operationWorker.query(message, userId);
                            case SOIL_ANALYSIS_QUERY -> soilAnalysisWorker.query(message, userId);
                            case AGROTERMOS_QUERY -> agroTermosWorker.query(message, userId);
                            case AGROFIT_QUERY -> agrofitWorker.query(message, userId);
                            case RESPONDE_AGRO_QUERY -> respondeAgroWorker.query(message, userId);
                            case ORCHESTRATOR_QUERY -> orchestratorWorker.query(message, userId);
                            default -> orchestratorWorker.query(message, userId);
                        }));
    }
}
