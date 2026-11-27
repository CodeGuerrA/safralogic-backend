package com.safralogic.backend.modules.ai.infrastructure.agent.tools;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

import com.safralogic.backend.modules.ai.application.exception.StaleProposalException;
import com.safralogic.backend.modules.ai.application.exception.UndoConflictException;
import com.safralogic.backend.modules.ai.domain.model.ActionCommand;
import com.safralogic.backend.modules.ai.domain.model.ActionResult;
import com.safralogic.backend.modules.ai.domain.model.UndoPlan;

/**
 * A forma comum de toda edição e remarcação. Na hora de gravar, lê o registro pela fachada (com o dono do
 * token), grava só os campos que mudam e entrega a ação inversa.
 *
 * <p>
 * O desfazer é compare-and-set por campo (as entidades não têm {@code @Version}): relê o registro e, se cada
 * campo que a ação mudou ainda tem o valor que ela escreveu, devolve SÓ esses campos, sem tocar no resto. Se
 * algum já mudou, nada é gravado e o desfazer falha com {@link UndoConflictException}: devolver o valor velho
 * apagaria o que a pessoa fez em outra tela.
 */
public final class ReversibleEdit {

    private ReversibleEdit() {
    }

    /** Os valores a gravar por campo; o que não está na lista fica como está no registro. */
    public static final class Values {
        private final Map<String, Object> byKey;

        private Values(Map<String, Object> byKey) {
            this.byKey = byKey;
        }

        @SuppressWarnings("unchecked")
        public <T> T of(String key, T current) {
            return byKey.containsKey(key) ? (T) byKey.get(key) : current;
        }
    }

    /**
     * @param shown       o registro como o cartão de Confirmar mostrou; se na hora do clique um campo proposto já
     *                    não tem o valor mostrado, a proposta vence ({@link StaleProposalException})
     * @param readCurrent lê o registro atual pela fachada (confere o dono)
     * @param fields      os campos propostos; só os que diferem do atual são gravados e desfeitos
     * @param write       grava o registro: parte do estado lido e troca só os campos de {@link Values}
     */
    public static <S> ActionCommand of(Supplier<S> readCurrent, S shown, List<Edits.Field<S>> fields,
            BiConsumer<S, Values> write, String savedMessage, String undoSummary, String undoMessage, String link) {
        return of(readCurrent, shown, fields, write, write, savedMessage, undoSummary, undoMessage, link);
    }

    /**
     * Como {@link #of(Supplier, Object, List, BiConsumer, String, String, String, String)}, com uma gravação própria
     * para o desfazer: serve ao registro cuja volta ao "sem valor" não é o mesmo comando da ida (a colheita, que na
     * ida completa a área com a do talhão e na volta devolve o que estava).
     */
    public static <S> ActionCommand of(Supplier<S> readCurrent, S shown, List<Edits.Field<S>> fields,
            BiConsumer<S, Values> write, BiConsumer<S, Values> undoWrite, String savedMessage, String undoSummary,
            String undoMessage, String link) {
        return () -> {
            S before = readCurrent.get();
            List<Edits.Field<S>> changed = Edits.changed(before, fields);
            if (changed.isEmpty()) {
                // Nada mudaria (alguém já deixou assim): não grava e não diz "atualizado".
                return ActionResult.saved("Nada foi alterado: o registro já estava com esses dados.", link);
            }
            boolean stale = Edits.changed(shown, fields).stream()
                    .anyMatch(field -> !field.matches(field.read().apply(before), field.read().apply(shown)));
            if (stale) {
                throw new StaleProposalException();
            }
            Map<String, Object> written = new HashMap<>();
            Map<String, Object> previous = new HashMap<>();
            for (Edits.Field<S> field : changed) {
                written.put(field.key(), field.proposed());
                previous.put(field.key(), field.read().apply(before));
            }
            write.accept(before, new Values(written));

            UndoPlan undo = new UndoPlan(List.of(undoSummary), () -> {
                S now = readCurrent.get();
                boolean untouched = changed.stream()
                        .allMatch(field -> field.matches(field.read().apply(now), field.proposed()));
                if (!untouched) {
                    throw new UndoConflictException();
                }
                undoWrite.accept(now, new Values(previous));
                return ActionResult.saved(undoMessage, link);
            });
            return ActionResult.savedWithUndo(savedMessage, link, undo);
        };
    }
}
