package com.safralogic.backend.modules.ai.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.application.exception.InvalidActionInputException;
import com.safralogic.backend.modules.ai.domain.enums.ActionStatus;
import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.domain.enums.RequiredInput;
import com.safralogic.backend.modules.ai.domain.model.ActionInput;
import com.safralogic.backend.modules.ai.domain.model.ActionOutcome;
import com.safralogic.backend.modules.ai.domain.model.ActionResult;
import com.safralogic.backend.modules.ai.domain.model.PendingAction;
import com.safralogic.backend.modules.ai.infrastructure.agent.privacy.DocumentMaskingFixtures;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.DocumentInputCommand;
import com.safralogic.backend.modules.producer.domain.dto.response.ValidDocument;
import com.safralogic.backend.modules.producer.domain.enums.DocumentType;

/**
 * O CPF/CNPJ do cadastro pelo chat vem digitado no cartão, no corpo do confirmar. Faltou ou é inválido: 400 e a ação
 * continua esperando, para a pessoa corrigir. A ação que não pede nada continua confirmando sem corpo.
 */
class PendingActionConfirmInputTest {

    private static final String OWNER = "kc-dono";

    private final PendingActionFixtures.Setup setup = PendingActionFixtures.setup();
    private final PendingActionService service = setup.service;
    private final AtomicReference<ValidDocument> written = new AtomicReference<>();

    private PendingAction proposeProducer() {
        return service.proposeWithInput(OWNER, OWNER, ActionType.CREATE, List.of("Produtor: Ana"), null,
                DocumentInputCommand.of(DocumentMaskingFixtures.documentCheck(), document -> {
                    written.set(document);
                    return ActionResult.saved("Produtor Ana cadastrado.", "/produtores/1");
                }));
    }

    @Test
    void proposal_declaresThatTheCardAsksForTheDocument() {
        assertThat(proposeProducer().requiredInput()).isEqualTo(RequiredInput.DOCUMENT);
    }

    @Test
    void confirm_withAValidCpf_writesTheDigitsAndTheInferredType() {
        PendingAction action = proposeProducer();

        ActionOutcome outcome = service.confirm(action.id(), OWNER, new ActionInput("529.982.247-25"));

        assertThat(outcome.status()).isEqualTo(ActionStatus.SAVED);
        assertThat(written.get()).isEqualTo(new ValidDocument("52998224725", DocumentType.CPF));
    }

    @Test
    void confirm_withoutTheDocument_is400_andTheActionKeepsWaiting() {
        PendingAction action = proposeProducer();

        assertThatThrownBy(() -> service.confirm(action.id(), OWNER, ActionInput.NONE))
                .isInstanceOf(InvalidActionInputException.class)
                .hasMessage("Informe um CPF ou CNPJ válido.");
        assertThatThrownBy(() -> service.confirm(action.id(), OWNER))
                .isInstanceOf(InvalidActionInputException.class);

        assertThat(written.get()).isNull();
        assertThat(service.confirm(action.id(), OWNER, new ActionInput("11.222.333/0001-81")).status())
                .isEqualTo(ActionStatus.SAVED);
        assertThat(written.get().type()).isEqualTo(DocumentType.CNPJ);
    }

    @Test
    void confirm_withAnInvalidDocument_is400_neverEchoesIt_andTheActionKeepsWaiting() {
        PendingAction action = proposeProducer();

        assertThatThrownBy(() -> service.confirm(action.id(), OWNER, new ActionInput("529.982.247-26")))
                .isInstanceOf(InvalidActionInputException.class)
                .satisfies(e -> {
                    assertThat(e.getMessage()).doesNotContain("529");
                    assertThat(((InvalidActionInputException) e).getPublicCode()).isEqualTo("INVALID_DOCUMENT");
                });

        assertThat(written.get()).isNull();
        assertThat(setup.store.findIfOwner(action.id(), OWNER, action.kind())).isPresent();
        assertThat(service.confirm(action.id(), OWNER, new ActionInput("52998224725")).status())
                .isEqualTo(ActionStatus.SAVED);
    }

    @Test
    void confirm_ofAnActionThatNeedsNoTyping_worksWithoutBody_andIgnoresADocumentSentAnyway() {
        AtomicReference<Integer> writes = new AtomicReference<>(0);
        PendingAction first = service.propose(OWNER, OWNER, ActionType.UPDATE, List.of("Fazenda: Esperança"), null,
                () -> {
                    writes.set(writes.get() + 1);
                    return ActionResult.saved("Fazenda atualizada.", "/fazendas/1");
                });

        assertThat(first.requiredInput()).isNull();
        assertThat(service.confirm(first.id(), OWNER, ActionInput.NONE).status()).isEqualTo(ActionStatus.SAVED);

        PendingAction second = service.propose(OWNER, OWNER, ActionType.UPDATE, List.of("Fazenda: Esperança"), null,
                () -> {
                    writes.set(writes.get() + 1);
                    return ActionResult.saved("Fazenda atualizada.", "/fazendas/1");
                });
        assertThat(service.confirm(second.id(), OWNER, new ActionInput("lixo")).status())
                .isEqualTo(ActionStatus.SAVED);
        assertThat(writes.get()).isEqualTo(2);
    }
}
