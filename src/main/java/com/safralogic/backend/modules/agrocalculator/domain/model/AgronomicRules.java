package com.safralogic.backend.modules.agrocalculator.domain.model;

/**
 * Versão das regras agronômicas da calculadora, a mesma que o app mobile carrega para calcular
 * sem sinal ({@code rulesVersion}, em {@code lib/features/calculator/engine/rules_version.dart}).
 *
 * Sobe sempre que uma tabela, fórmula, texto de passo ou regra de arredondamento deste módulo muda,
 * nos dois lados juntos: o app compara a sua com a do servidor e, defasada, avisa e prefere o
 * servidor. O teste {@code RulesVersionVectorsTest} grava esta constante nos vetores do app, e o
 * teste do app falha se as duas divergirem.
 */
public final class AgronomicRules {

    public static final String RULES_VERSION = "2026.11.05-1";

    private AgronomicRules() {
    }
}
