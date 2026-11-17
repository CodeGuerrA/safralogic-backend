package com.safralogic.backend.modules.zarc.infrastructure.external;

/** A tábua veio num formato que o sistema não aceita (colunas faltando, linhas ruins demais): a safra é abortada. */
public class ZarcSourceFormatException extends IllegalStateException {

    public ZarcSourceFormatException(String message) {
        super(message);
    }
}
