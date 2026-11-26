package com.safralogic.backend.modules.operation.application.facade;

/** Papel das ferramentas do assistente de operações: cadastrar, reagendar, procurar, concluir e lançar custo. */
public interface OperationAssistantAccess extends OperationRegistrar, OperationSearchLister, OperationCompleter,
        OperationCostEditor, OperationWithoutCostLister {
}
