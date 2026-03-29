package com.safralogic.backend.modules.ai.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.ai.application.worker.*;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

@Service
@RequiredArgsConstructor
public class AiService {

    private final OcrWorker ocrWorker;
    private final ProducerWorker producerCreationWorker;
    private final FarmWorker farmCreationWorker;
    private final FieldWorker fieldWorker;
    private final OperationWorker operationQueryWorker;
    private final SoilAnalysisWorker soilAnalysisQueryWorker;
    private final ChatWorker chatWorker;
    private final RouterWorker routerWorker;
    private final FlowStateService flowStateService;

    public Flux<String> sendMessage(String message, String fileBase64, String mimeType, String userId) {
        if (fileBase64 != null && !fileBase64.isEmpty()) {
            return ocrWorker.extractTextStream(fileBase64, mimeType, message);
        }

        FlowState currentFlow = flowStateService.getFlow(userId);

        if (currentFlow == FlowState.REGISTRATION_ACTIVE) {
            return routerWorker.classifyWithContext(message)
                    .flatMapMany(decision -> decision == RouteDecision.GENERAL
                            ? chatWorker.chat(message)
                            : producerCreationWorker.guide(message, userId));
        }

        if (currentFlow == FlowState.FARM_CREATION_ACTIVE) {
            return routerWorker.classifyFarmContext(message)
                    .flatMapMany(decision -> decision == RouteDecision.GENERAL
                            ? chatWorker.chat(message)
                            : farmCreationWorker.guide(message, userId));
        }

        if (currentFlow == FlowState.FIELD_CREATION_ACTIVE) {
            return routerWorker.classifyFieldContext(message)
                    .flatMapMany(decision -> decision == RouteDecision.GENERAL
                            ? chatWorker.chat(message)
                            : fieldWorker.guide(message, userId));
        }

        return routerWorker.classifyIntent(message)
                .flatMapMany(decision -> switch (decision) {
                    case PRODUCER_REGISTRATION -> {
                        flowStateService.setFlow(userId, FlowState.REGISTRATION_ACTIVE);
                        yield producerCreationWorker.guide(message, userId);
                    }
                    case FARM_CREATION -> {
                        flowStateService.setFlow(userId, FlowState.FARM_CREATION_ACTIVE);
                        yield farmCreationWorker.guide(message, userId);
                    }
                    case FIELD_CREATION -> {
                        flowStateService.setFlow(userId, FlowState.FIELD_CREATION_ACTIVE);
                        yield fieldWorker.guide(message, userId);
                    }
                    case OPERATION_QUERY -> operationQueryWorker.query(message, userId);
                    case SOIL_ANALYSIS_QUERY -> soilAnalysisQueryWorker.query(message, userId);
                    default -> chatWorker.chat(message);
                });
    }
}
