package com.safralogic.backend.modules.zarc.domain.model;

/** Uma linha da tábua na importação: a janela e o município a que ela pertence. */
public record MunicipalityWindow(ZarcMunicipality municipality, PlantingWindow window) {
}
