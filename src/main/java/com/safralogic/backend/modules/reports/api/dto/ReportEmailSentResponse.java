package com.safralogic.backend.modules.reports.api.dto;

import com.safralogic.backend.modules.reports.domain.dto.ReportEmailDelivery;

public record ReportEmailSentResponse(String recipientName, String recipientEmail) {

    public static ReportEmailSentResponse from(ReportEmailDelivery delivery) {
        return new ReportEmailSentResponse(delivery.recipientName(), delivery.recipientEmail());
    }
}
