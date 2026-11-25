package com.safralogic.backend.modules.ai.application.service;

import java.util.List;

import com.safralogic.backend.modules.ai.application.port.AttachmentReader;
import com.safralogic.backend.modules.ai.application.port.IntentClassifier;
import com.safralogic.backend.modules.ai.application.port.Specialist;

/** Monta o AiService com as mesmas peças que o Spring liga: o despachante dos especialistas e o ciclo de espera. */
final class AiServiceFixtures {

    private AiServiceFixtures() {
    }

    static AiService aiService(AttachmentReader attachmentReader, FlowStateService flowStateService,
            IntentClassifier classifier, RefusalHandback refusalHandback, SuspendedTaskService suspended,
            List<Specialist> specialists) {
        SpecialistDispatcher dispatcher = new SpecialistDispatcher(specialists, flowStateService, refusalHandback);
        SuspendResumeCycle cycle = new SuspendResumeCycle(suspended, flowStateService, dispatcher);
        return new AiService(attachmentReader, flowStateService, classifier, dispatcher, cycle);
    }
}
