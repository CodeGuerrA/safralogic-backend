package com.safralogic.backend.modules.sync.domain.model;

import java.time.LocalDateTime;

/**
 * O que o cursor guarda: onde a leitura parou e quando ele foi emitido. A idade conta da emissão, não da
 * data da última linha: quem não teve alteração por meses não perdeu exclusão nenhuma.
 *
 * <p>{@code readStartedAt} só existe no cursor de CONTINUAÇÃO, o que sai de uma página com mais páginas
 * depois: é a hora em que a leitura começou, e é dela que sai o teto da janela ao fim da última página.
 * No cursor de fim de leitura ele é nulo.
 */
public record SyncCursor(SyncPosition position, LocalDateTime issuedAt, LocalDateTime readStartedAt) {

    /** Cursor de fim de leitura. */
    public SyncCursor(SyncPosition position, LocalDateTime issuedAt) {
        this(position, issuedAt, null);
    }

    public boolean continuesARead() {
        return readStartedAt != null;
    }
}
