package com.safralogic.backend.modules.alert.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.alert.domain.entity.Alert;

/** Papel de quem só lê os alertas do usuário (hoje, o assistente): listar e contar os não lidos. Sempre do dono do token. */
public interface AlertReader {

    Page<Alert> list(String userId, boolean includeResolved, Pageable pageable);

    long countUnread(String userId);
}
