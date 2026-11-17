package com.safralogic.backend.modules.zarc.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Códigos de erro do módulo Zarc. */
@Getter
@RequiredArgsConstructor
public enum ZarcErrorCode {

    INVALID_SOIL_CODE("zarc.invalid-soil-code"),
    INVALID_MANAGEMENT("zarc.invalid-management"),
    INVALID_MANAGEMENT_LEVEL("zarc.invalid-management-level"),
    /** O grupo de ciclo da cultivar não existe na janela do talhão para a cultura da safra: 422. */
    CULTIVAR_CYCLE_NOT_IN_WINDOW("zarc.cultivar-cycle-not-in-window"),
    /** Sem janela para o talhão (falta município, laudo, cultura com ZARC...): 422, com o motivo no detalhe. */
    WINDOW_UNAVAILABLE("zarc.window-unavailable");

    private final String messageKey;
}
