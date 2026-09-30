package com.safralogic.backend.modules.agrocalculator.domain.service.interpretation;

/**
 * As tabelas de interpretação de um manual regional (Strategy): cada região escolhe a sua por
 * atributo, com regras que não se repetem entre manuais — o K do Cerrado muda com a CTC, o do
 * RS e SC com a CTC e o grupo da cultura, o de SP com nada.
 */
public interface RegionalInterpretation {

    /** O nome completo do manual, com edição, editores, editora e ano: é o que a tela cita. */
    String manual();

    TableChoice calcium(InterpretationContext context);

    TableChoice magnesium(InterpretationContext context);

    TableChoice potassium(InterpretationContext context);

    TableChoice baseSaturation(InterpretationContext context);

    TableChoice aluminumSaturation(InterpretationContext context);
}
