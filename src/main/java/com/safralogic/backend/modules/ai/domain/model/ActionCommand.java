package com.safralogic.backend.modules.ai.domain.model;

/**
 * Padrão Command: o que será gravado fica guardado, sem executar, até a pessoa confirmar. Quem o monta
 * já fechou nele o dono e os dados; quem o guarda não sabe o que ele faz.
 */
@FunctionalInterface
public interface ActionCommand {

    /** Grava de verdade. Erro de negócio da fachada sobe como exceção e vira "falhou" para a pessoa. */
    ActionResult execute();
}
