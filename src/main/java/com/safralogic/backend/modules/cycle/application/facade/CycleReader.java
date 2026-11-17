package com.safralogic.backend.modules.cycle.application.facade;

/** Papel de quem lê uma safra do usuário e o resultado dela (hoje, o relatório); confere o dono. */
public interface CycleReader extends OwnedCycleFinder, CycleResultReader {
}
