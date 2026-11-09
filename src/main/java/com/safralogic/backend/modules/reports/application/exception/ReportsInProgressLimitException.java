package com.safralogic.backend.modules.reports.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.shared.exception.BusinessException;

/**
 * 429 quando a pessoa já tem o máximo de relatórios em geração: a fila de montagem é de todos, e um só usuário
 * não pode ocupá-la. O código é estável para o app esperar um terminar antes de pedir outro.
 */
public class ReportsInProgressLimitException extends BusinessException {

    public ReportsInProgressLimitException(int limit) {
        super("report.in-progress-limit", "Limite de " + limit + " relatórios em geração atingido",
                HttpStatus.TOO_MANY_REQUESTS);
    }

    @Override
    public String getPublicCode() {
        return "REPORTS_IN_PROGRESS_LIMIT";
    }
}
