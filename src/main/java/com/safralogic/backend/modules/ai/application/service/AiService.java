package com.safralogic.backend.modules.ai.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.ai.application.worker.ChatWorker;
import com.safralogic.backend.modules.ai.application.worker.FarmCreationWorker;
import com.safralogic.backend.modules.ai.application.worker.FlowState;
import com.safralogic.backend.modules.ai.application.worker.OcrWorker;
import com.safralogic.backend.modules.ai.application.worker.OperationQueryWorker;
import com.safralogic.backend.modules.ai.application.worker.ProducerCreationWorker;
import com.safralogic.backend.modules.ai.application.worker.SoilAnalysisQueryWorker;
import com.safralogic.backend.modules.ai.application.worker.RouteDecision;
import com.safralogic.backend.modules.ai.application.worker.RouterWorker;

import reactor.core.publisher.Flux;

@Service
public class AiService {

    private final OcrWorker ocrWorker;
    private final ProducerCreationWorker producerCreationWorker;
    private final FarmCreationWorker farmCreationWorker;
    private final OperationQueryWorker operationQueryWorker;
    private final SoilAnalysisQueryWorker soilAnalysisQueryWorker;
    private final ChatWorker chatWorker;
    private final RouterWorker routerWorker;
    private final FlowStateService flowStateService;

    public AiService(OcrWorker ocrWorker,
            ProducerCreationWorker producerCreationWorker,
            FarmCreationWorker farmCreationWorker,
            OperationQueryWorker operationQueryWorker,
            SoilAnalysisQueryWorker soilAnalysisQueryWorker,
            ChatWorker chatWorker,
            RouterWorker routerWorker,
            FlowStateService flowStateService) {
        this.ocrWorker = ocrWorker;
        this.producerCreationWorker = producerCreationWorker;
        this.farmCreationWorker = farmCreationWorker;
        this.operationQueryWorker = operationQueryWorker;
        this.soilAnalysisQueryWorker = soilAnalysisQueryWorker;
        this.chatWorker = chatWorker;
        this.routerWorker = routerWorker;
        this.flowStateService = flowStateService;
    }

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
                    case OPERATION_QUERY -> operationQueryWorker.query(message, userId);
                    case SOIL_ANALYSIS_QUERY -> soilAnalysisQueryWorker.query(message, userId);
                    default -> chatWorker.chat(message);
                });
    }
}
