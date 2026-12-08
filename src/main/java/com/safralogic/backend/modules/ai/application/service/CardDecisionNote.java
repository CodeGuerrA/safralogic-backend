package com.safralogic.backend.modules.ai.application.service;

import com.safralogic.backend.modules.ai.application.task.SuspendedTask;
import com.safralogic.backend.modules.ai.application.task.TaskText;
import com.safralogic.backend.modules.ai.domain.enums.ActionStatus;
import com.safralogic.backend.modules.ai.domain.model.ActionOutcome;
import com.safralogic.backend.modules.ai.domain.model.PendingAction;

/**
 * A nota que cada decisão tomada num cartão deixa na memória do especialista dono: confirmar (gravou ou falhou),
 * descartar, desfazer (desfez ou foi recusado) e o descarte da tarefa em espera. Sem ela o modelo não sabe o que a
 * pessoa decidiu: propõe de novo o descartado ou trata como vigente o que foi desfeito.
 *
 * <p>
 * Fonte única do texto. A nota nomeia o cartão (só as linhas que a pessoa viu, montadas pelo servidor) e diz que vale
 * só para ele: a memória dos especialistas de ferramentas é uma só, e uma nota genérica no fim dela era lida como se
 * falasse da tarefa em andamento. Nunca leva o que a pessoa digitou no cartão (o CPF/CNPJ), o link nem o texto de um
 * erro (que pode repetir dado da pessoa).
 */
final class CardDecisionNote {

    static final String PREFIX = "[Cartão] ";

    /** O resumo do cartão que entra na nota: poucas linhas, as que a pessoa já viu. */
    private static final int SUMMARY_LINES = 6;

    private CardDecisionNote() {
    }

    /** O clique em Confirmar: gravou ou o sistema recusou. */
    static String confirmed(PendingAction action, ActionOutcome outcome) {
        if (outcome.status() == ActionStatus.SAVED) {
            return PREFIX + "A pessoa confirmou o cartão de " + label(action) + " e ele foi gravado (" + card(action)
                    + "). Não proponha de novo o que já está gravado.";
        }
        return PREFIX + "A pessoa confirmou o cartão de " + label(action) + " (" + card(action)
                + "), mas nada foi gravado: o sistema recusou. Se ela quiser tentar de novo, proponha de novo.";
    }

    /** O clique em Descartar do cartão de Confirmar. */
    static String cancelled(PendingAction action) {
        return PREFIX + "A pessoa descartou o cartão de " + label(action) + " (" + card(action)
                + "). Nada foi gravado. Vale só para este cartão: outra tarefa em andamento na conversa continua. "
                + "Não proponha este de novo, a menos que ela peça.";
    }

    /** O clique em Desfazer: o registro voltou, ou o desfazer foi recusado e o gravado continua. */
    static String undone(PendingAction undo, ActionOutcome outcome) {
        if (outcome.status() == ActionStatus.UNDONE) {
            return PREFIX + "A pessoa desfez o que o cartão de " + label(undo) + " tinha gravado (" + card(undo)
                    + "). O registro voltou ao estado anterior: o que o cartão gravou não vale mais. "
                    + "Se ela pedir de novo, proponha de novo, com um cartão novo.";
        }
        return PREFIX + "A pessoa tentou desfazer o cartão de " + label(undo) + " (" + card(undo)
                + "), mas ele não foi desfeito: o registro mudou depois ou o sistema recusou. "
                + "O que o cartão gravou continua gravado.";
    }

    /** O clique em Descartar do cartão da tarefa em espera; o título passa pela mesma limpeza do retrato. */
    static String suspendedTaskDiscarded(SuspendedTask task) {
        String title = TaskText.line(task.title());
        return PREFIX + "A pessoa descartou a tarefa em espera \"" + title + "\"; nada dela foi gravado. "
                + "Vale só para essa tarefa: a tarefa em andamento na conversa, se houver, continua. "
                + "Não retome nem ofereça \"" + title + "\" de novo, a menos que ela peça.";
    }

    private static String label(PendingAction action) {
        return switch (action.type()) {
            case CREATE -> "cadastro";
            case UPDATE -> "edição";
            case SCHEDULE -> "agendamento";
            case RESCHEDULE -> "remarcação";
        };
    }

    private static String card(PendingAction action) {
        return String.join("; ", action.summaryLines().stream().limit(SUMMARY_LINES).toList());
    }
}
