package com.safralogic.backend.shared.exception.handler;

import org.springframework.context.MessageSource;
import org.springframework.context.NoSuchMessageException;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class I18nMessageResolver {

    private final MessageSource messageSource;

    public String resolve(String code) {
        try {
            return messageSource.getMessage(code, null, LocaleContextHolder.getLocale());
        } catch (NoSuchMessageException e) {
            log.debug("Mensagem i18n nao encontrada para codigo: {}", code);
            return code;
        }
    }

    public String resolveWithDetail(String baseCode) {
        return resolve(baseCode + ".detail");
    }
}
