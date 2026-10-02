package com.safralogic.backend.modules.agrocalculator.domain.service.interpretation;

import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretedAttribute;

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

    /** P pelo extrator que o laudo diz; sem extrator conhecido, sem classe (EXT-07). */
    TableChoice phosphorus(InterpretationContext context);

    /** MO na unidade da tabela do manual; o serviço converte e avisa quando cruza massa e volume. */
    TableChoice organicMatter(InterpretationContext context);

    TableChoice sulfur(InterpretationContext context);

    /** B, Cu, Fe, Mn ou Zn, com o extrator padrão do manual como premissa. */
    TableChoice micronutrient(InterpretedAttribute attribute, InterpretationContext context);
}
