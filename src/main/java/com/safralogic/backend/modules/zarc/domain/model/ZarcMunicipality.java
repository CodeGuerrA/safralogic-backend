package com.safralogic.backend.modules.zarc.domain.model;

/** Município como a Tábua de Risco o traz: geocódigo do IBGE, nome e UF. */
public record ZarcMunicipality(long ibgeCode, String name, String uf) {
}
