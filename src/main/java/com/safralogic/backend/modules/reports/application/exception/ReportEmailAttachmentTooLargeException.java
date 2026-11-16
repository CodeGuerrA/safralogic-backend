package com.safralogic.backend.modules.reports.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.shared.exception.BusinessException;

/** 422: o PDF passa do que cabe num e-mail; recusado antes de tentar o envio. */
public class ReportEmailAttachmentTooLargeException extends BusinessException {

    public ReportEmailAttachmentTooLargeException(Long reportId, long sizeBytes, long limitBytes) {
        super("report.email.attachment-too-large", "PDF do relatório " + reportId + " tem " + sizeBytes
                + " bytes; o limite é " + limitBytes, HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Override
    public String getPublicCode() {
        return "REPORT_EMAIL_ATTACHMENT_TOO_LARGE";
    }
}
