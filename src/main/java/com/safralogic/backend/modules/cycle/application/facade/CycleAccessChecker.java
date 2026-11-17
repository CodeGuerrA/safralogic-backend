package com.safralogic.backend.modules.cycle.application.facade;

/** Papel das guardas de acesso de quem tem safra: o dono confere a safra e, ao gravar, a safra em andamento. */
public interface CycleAccessChecker extends OwnedCycleFinder, WritableCycleFinder {
}
