package com.safralogic.backend.modules.reports.api.dto;

import com.safralogic.backend.modules.reports.application.service.ReportEmailService.Draft;

public record ReportEmailDraftResponse(String recipientName, String recipientEmail, String attachmentFileName,
        long attachmentSizeBytes,
        String farmName, String fieldName) {

    public static ReportEmailDraftResponse from(Draft draft) {
        return new ReportEmailDraftResponse(draft.recipientName(), draft.recipientEmail(),
                draft.attachmentFileName(), draft.attachmentSizeBytes(),
                draft.farmName(), draft.fieldName());
    }
}
