package com.safralogic.backend.modules.visit.application.facade;

/** Papel das ferramentas do assistente de visitas: procurar por talhão, ler, corrigir, agendar e finalizar. */
public interface VisitAssistantAccess extends VisitsByFieldLister, VisitEditor, VisitCreator, VisitFinalizer {
}
