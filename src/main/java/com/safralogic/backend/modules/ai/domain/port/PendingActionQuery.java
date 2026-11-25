package com.safralogic.backend.modules.ai.domain.port;

/** A consulta de quem só precisa saber se há uma ação esperando o clique, sem guardar nem retirar nada. */
public interface PendingActionQuery {

    /** Se o dono tem uma ação esperando o clique. */
    boolean hasPendingFor(String ownerId);
}
