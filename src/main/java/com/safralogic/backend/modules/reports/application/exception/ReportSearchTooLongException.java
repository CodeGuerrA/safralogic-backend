package com.safralogic.backend.modules.reports.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.shared.exception.BusinessException;

/** 400: o texto da busca no histórico passa do limite. */
public class ReportSearchTooLongException extends BusinessException {

    public ReportSearchTooLongException() {
        super("report.search-too-long", "Busca de relatórios acima do limite de caracteres", HttpStatus.BAD_REQUEST);
    }

    @Override
    public String getPublicCode() {
        return "REPORT_SEARCH_TOO_LONG";
    }
}
