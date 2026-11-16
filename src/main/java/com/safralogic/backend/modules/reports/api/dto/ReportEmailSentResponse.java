package com.safralogic.backend.modules.reports.api.dto;

import com.safralogic.backend.modules.reports.application.service.ReportEmailService.Delivery;

public record ReportEmailSentResponse(String recipientName, String recipientEmail) {

    public static ReportEmailSentResponse from(Delivery delivery) {
        return new ReportEmailSentResponse(delivery.recipientName(), delivery.recipientEmail());
    }
}
