package com.safralogic.backend.modules.soilanalysis.domain.exception;

/**
 * A conferência depois da redação ainda achou dado pessoal no laudo: ele não vai para o modelo (falha segura). A
 * mensagem traz só páginas e tipos, nunca o valor, porque vai para o log.
 */
public class PersonalDataLeakException extends RuntimeException {

    public PersonalDataLeakException(String message) {
        super(message);
    }
}
