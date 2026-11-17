package com.safralogic.backend.modules.alert.domain.port;

import java.util.List;

import com.safralogic.backend.modules.alert.domain.entity.Alert;

/** Papel de quem lê os alertas ainda abertos para conferir se a causa continua de pé (a reconciliação). */
public interface OpenAlertsReader {

    List<Alert> findOpenByUserId(String userId);

    /** Abertos do sistema com id maior que {@code afterId}, por id crescente: a rotina diária anda por páginas. */
    List<Alert> findOpenAfterId(long afterId, int limit);
}
