package com.safralogic.backend.modules.ndvi.domain.enums;

/** Confiança do valor numa imagem. Só CLEAR entra na leitura do vigor. */
public enum ObservationQuality {
    /** Pixel sem nuvem nem sombra. */
    CLEAR,
    /** Nuvem, cirro, sombra de nuvem ou neve no pixel: o valor mede a nuvem, não a lavoura. */
    CLOUDY,
    /** Pixel saturado, defeituoso ou sem classificação: valor duvidoso. */
    UNRELIABLE
}
