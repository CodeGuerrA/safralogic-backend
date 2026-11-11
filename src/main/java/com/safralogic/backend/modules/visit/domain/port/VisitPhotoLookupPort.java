package com.safralogic.backend.modules.visit.domain.port;

import java.util.List;

import com.safralogic.backend.modules.visit.domain.entity.Visit;

/** Caminho da foto de volta para a visita, usado para conferir de quem a foto é. */
public interface VisitPhotoLookupPort {

    /** Visitas cuja lista de fotos menciona a chave (candidatas: a chave exata é conferida por quem chama). */
    List<Visit> findAllWithPhoto(String objectKey);
}
