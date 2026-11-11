package com.safralogic.backend.modules.visit.domain.port;

import java.util.Optional;
import java.util.UUID;

import com.safralogic.backend.modules.visit.domain.entity.Visit;
import java.util.List;

public interface VisitFindPort {
    Optional<Visit> findById(Long id);

    /**
     * Como {@link #findById}, mas trava a linha até o fim da transação de quem chama (SELECT ... FOR UPDATE).
     * Só para ler-alterar-gravar sobre a lista de fotos: o segundo envio simultâneo espera o primeiro gravar e
     * lê a lista já com a foto dele. Precisa de transação aberta no chamador.
     */
    Optional<Visit> findByIdForUpdate(Long id);
    boolean existsOpenByCycleId(Long cycleId);

    /** Visita ativa que este usuário criou com este identificador de envio; nunca a de outro usuário. */
    Optional<Visit> findByUsuarioIdAndClientRequestId(String usuarioId, UUID clientRequestId);

    /** Visitas cuja lista de fotos menciona a chave (candidatas: a chave exata é conferida por quem chama). */
    List<Visit> findAllWithPhoto(String objectKey);
}
