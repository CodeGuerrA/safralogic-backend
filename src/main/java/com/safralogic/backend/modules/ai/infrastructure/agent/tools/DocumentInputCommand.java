package com.safralogic.backend.modules.ai.infrastructure.agent.tools;

import java.util.Optional;
import java.util.function.Function;

import com.safralogic.backend.modules.ai.domain.enums.RequiredInput;
import com.safralogic.backend.modules.ai.domain.model.ActionInput;
import com.safralogic.backend.modules.ai.domain.model.ActionResult;
import com.safralogic.backend.modules.ai.domain.model.InputActionCommand;
import com.safralogic.backend.modules.producer.application.facade.DocumentNumberCheck;
import com.safralogic.backend.modules.producer.domain.dto.response.ValidDocument;

/**
 * A gravação que precisa do CPF/CNPJ digitado no cartão (LGPD): o número vai do cartão ao servidor no confirmar e
 * nunca passa pelo modelo. A conferência do dígito é a do módulo de produtor ({@link DocumentNumberCheck}).
 */
public final class DocumentInputCommand implements InputActionCommand {

    private final DocumentNumberCheck documentCheck;
    private final Function<ValidDocument, ActionResult> write;

    private DocumentInputCommand(DocumentNumberCheck documentCheck, Function<ValidDocument, ActionResult> write) {
        this.documentCheck = documentCheck;
        this.write = write;
    }

    /** @param write grava com os dígitos e o tipo já conferidos */
    public static DocumentInputCommand of(DocumentNumberCheck documentCheck,
            Function<ValidDocument, ActionResult> write) {
        return new DocumentInputCommand(documentCheck, write);
    }

    @Override
    public RequiredInput requiredInput() {
        return RequiredInput.DOCUMENT;
    }

    @Override
    public boolean accepts(ActionInput input) {
        return parse(input).isPresent();
    }

    @Override
    public ActionResult execute(ActionInput input) {
        // O serviço só executa depois de accepts; a mensagem nunca leva o número.
        return write.apply(parse(input).orElseThrow(() -> new IllegalStateException("Documento não conferido.")));
    }

    private Optional<ValidDocument> parse(ActionInput input) {
        return input == null ? Optional.empty() : documentCheck.parse(input.document());
    }
}
