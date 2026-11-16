package com.safralogic.backend.modules.reports.api.dto;

import com.safralogic.backend.modules.reports.domain.dto.ReportEmailDraft;

public record ReportEmailDraftResponse(String recipientName, String recipientEmail, String attachmentFileName,
        long attachmentSizeBytes,
        String farmName, String fieldName) {

    public static ReportEmailDraftResponse from(ReportEmailDraft draft) {
        return new ReportEmailDraftResponse(draft.recipientName(), draft.recipientEmail(),
                draft.attachmentFileName(), draft.attachmentSizeBytes(),
                draft.farmName(), draft.fieldName());
    }
}
