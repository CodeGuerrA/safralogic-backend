package com.safralogic.backend.modules.agrocalculator.domain.dto;

/**
 * O laudo e a camada que a pessoa escolheu, como ela os viu na lista: o número ou o rótulo. Nunca é id: o texto só
 * casa com os laudos e as camadas do dono daquele talhão.
 *
 * @param report o laudo escolhido; vazio quando ainda não escolheu
 * @param layer  a camada ou amostra escolhida; vazio quando ainda não escolheu
 */
public record SoilSelection(String report, String layer) {

    /** Nada escolhido ainda: a conta pede o laudo antes de tudo. */
    public static final SoilSelection NONE = new SoilSelection(null, null);
}
