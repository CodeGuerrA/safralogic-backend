package com.safralogic.backend.modules.ai.application.task;

/** Um dado que a pessoa já informou numa coleta, com o rótulo que ela vê na tela. */
public record CollectedItem(String label, String value) {
}
