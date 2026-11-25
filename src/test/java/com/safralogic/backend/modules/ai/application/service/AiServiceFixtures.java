package com.safralogic.backend.modules.ai.application.service;

import java.util.List;

import com.safralogic.backend.modules.ai.application.port.AiUserQuotaPort;
import com.safralogic.backend.modules.ai.application.port.AttachmentReader;
import com.safralogic.backend.modules.ai.application.port.ConversationNotes;
import com.safralogic.backend.modules.ai.application.port.IntentClassifier;
import com.safralogic.backend.modules.ai.application.port.Specialist;

/** Monta o AiService com as mesmas peças que o Spring liga: o despachante dos especialistas e o ciclo de espera. */
final class AiServiceFixtures {

    private AiServiceFixtures() {
    }

    static AiService aiService(AttachmentReader attachmentReader, FlowStateService flowStateService,
            IntentClassifier classifier, RefusalHandback refusalHandback, SuspendedTaskService suspended,
            List<Specialist> specialists) {
        return aiService(attachmentReader, flowStateService, classifier, refusalHandback, suspended, specialists,
                (conversationId, text) -> {
                });
    }

    /** Como o outro, com as notas da conversa nas mãos do teste (para ver o que a retomada gravou). */
    static AiService aiService(AttachmentReader attachmentReader, FlowStateService flowStateService,
            IntentClassifier classifier, RefusalHandback refusalHandback, SuspendedTaskService suspended,
            List<Specialist> specialists, ConversationNotes notes) {
        return aiService(attachmentReader, flowStateService, classifier, refusalHandback, suspended, specialists, notes,
                userId -> true);
    }

    /** Como o outro, com o limite por pessoa nas mãos do teste. */
    static AiService aiService(AttachmentReader attachmentReader, FlowStateService flowStateService,
            IntentClassifier classifier, RefusalHandback refusalHandback, SuspendedTaskService suspended,
            List<Specialist> specialists, AiUserQuotaPort quota) {
        return aiService(attachmentReader, flowStateService, classifier, refusalHandback, suspended, specialists,
                (conversationId, text) -> {
                }, quota);
    }

    private static AiService aiService(AttachmentReader attachmentReader, FlowStateService flowStateService,
            IntentClassifier classifier, RefusalHandback refusalHandback, SuspendedTaskService suspended,
            List<Specialist> specialists, ConversationNotes notes, AiUserQuotaPort quota) {
        SpecialistDispatcher dispatcher = new SpecialistDispatcher(specialists, flowStateService, refusalHandback,
                notes);
        SuspendResumeCycle cycle = new SuspendResumeCycle(suspended, flowStateService, dispatcher);
        return new AiService(attachmentReader, flowStateService, classifier, dispatcher, cycle, quota);
    }
}
