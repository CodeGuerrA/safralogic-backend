package com.safralogic.backend.modules.field.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.field.domain.entity.Field;

/**
 * Port de Saída: restaurar um talhão excluído (soft delete). A posse é checada na própria consulta:
 * só o dono da fazenda alcança o talhão, e uma fazenda excluída não deixa o talhão voltar.
 */
public interface FieldRestorePort {

    /** @return o talhão restaurado, ou vazio se não existe excluído para este dono. */
    Optional<Field> restore(Long id, String userId);
}
