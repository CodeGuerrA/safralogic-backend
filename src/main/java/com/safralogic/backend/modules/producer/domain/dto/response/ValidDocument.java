package com.safralogic.backend.modules.producer.domain.dto.response;

import com.safralogic.backend.modules.producer.domain.enums.DocumentType;

/**
 * Um CPF ou CNPJ que passou no dígito verificador.
 *
 * @param digits só os dígitos (11 no CPF, 14 no CNPJ); é o que vira hash na gravação, nunca vai para log nem resposta
 * @param type   tirado da quantidade de dígitos
 */
public record ValidDocument(String digits, DocumentType type) {

    /** Sem o número: o toString padrão do record levaria o CPF/CNPJ a qualquer log que imprimisse o objeto. */
    @Override
    public String toString() {
        return "ValidDocument[type=" + type + "]";
    }
}
