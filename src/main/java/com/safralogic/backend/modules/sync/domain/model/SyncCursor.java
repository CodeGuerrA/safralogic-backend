package com.safralogic.backend.modules.sync.domain.model;

import java.time.LocalDateTime;

/**
 * O que o cursor guarda: onde a leitura parou e quando ele foi emitido. A idade conta da emissão, não da
 * data da última linha: quem não teve alteração por meses não perdeu exclusão nenhuma.
 */
public record SyncCursor(SyncPosition position, LocalDateTime issuedAt) {
}
