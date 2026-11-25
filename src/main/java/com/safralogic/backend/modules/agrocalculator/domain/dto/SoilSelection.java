package com.safralogic.backend.modules.agrocalculator.domain.dto;

/**
 * O laudo, a camada e o método que a pessoa escolheu, como ela os viu na lista: o número ou o título. Nunca é id: o
 * texto só casa com os laudos e as camadas do dono daquele talhão.
 *
 * @param report o laudo escolhido; vazio quando ainda não escolheu
 * @param layer  a camada ou amostra escolhida; vazio quando ainda não escolheu
 * @param method o número que a pessoa digitou para o método de calagem; o método dito por nome já chega como tipo.
 *               Vazio quando não digitou número
 */
public record SoilSelection(String report, String layer, String method) {

    /** Nada escolhido ainda: a conta pede o laudo antes de tudo. */
    public static final SoilSelection NONE = new SoilSelection(null, null, null);

    public SoilSelection(String report, String layer) {
        this(report, layer, null);
    }
}
