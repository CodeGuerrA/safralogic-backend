package com.safralogic.backend.modules.agrocalculator.domain.dto;

/**
 * Uma opção da escolha que a calculadora pede (laudo, camada ou método): o título e o detalhe vão separados, sem
 * número e sem frase pronta, para quem mostra a lista decidir como desenhá-la. A posição na lista é o número que a
 * pessoa vê.
 *
 * @param title  o nome da opção (o arquivo do laudo, a camada, o método)
 * @param detail o que desempata ou explica ("Lido em 27/08/2026, 10h09", "Recomendada"); {@code null} quando não há
 */
public record SoilChoiceOption(String title, String detail) {
}
