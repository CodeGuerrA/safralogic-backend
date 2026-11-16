package com.safralogic.backend.modules.reports.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.shared.exception.BusinessException;

/**
 * 400 com código estável: o produtor dono do relatório não tem e-mail cadastrado. A tela decide pelo código
 * e leva a pessoa à ficha do produtor, sem ler texto.
 */
public class ProducerEmailMissingException extends BusinessException {

    public ProducerEmailMissingException(Long producerId) {
        super("report.email.producer-without-email", "Produtor " + producerId + " sem e-mail cadastrado",
                HttpStatus.BAD_REQUEST);
    }

    @Override
    public String getPublicCode() {
        return "PRODUCER_EMAIL_MISSING";
    }
}
