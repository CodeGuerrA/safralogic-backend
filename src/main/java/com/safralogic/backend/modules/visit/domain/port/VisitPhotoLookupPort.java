package com.safralogic.backend.modules.visit.domain.port;

import java.util.List;

import com.safralogic.backend.modules.visit.domain.entity.Visit;

/** Caminho da foto de volta para a visita, usado para conferir de quem a foto é. */
public interface VisitPhotoLookupPort {

    /**
     * Visitas dos talhões das fazendas do usuário cuja lista de fotos menciona a chave (candidatas: a chave
     * exata é conferida por quem chama). A busca nunca olha visita de outra conta: chave curta ou inventada
     * não varre o banco inteiro, e a foto de outro dono é indistinguível de foto inexistente.
     */
    List<Visit> findAllWithPhoto(String objectKey, String userId);
}
