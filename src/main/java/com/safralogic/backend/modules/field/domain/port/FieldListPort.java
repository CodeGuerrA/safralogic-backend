package com.safralogic.backend.modules.field.domain.port;

import java.util.Collection;
import java.util.List;

import com.safralogic.backend.modules.field.domain.dto.response.FieldOwnerSummary;
import com.safralogic.backend.modules.field.domain.dto.response.FieldResponseDetails;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

/**
 * Port de Saída: Listar Fields (Talhões).
 */
public interface FieldListPort {
    PageResult<Field> findAll(Long farmId, String userId, PageQuery pageQuery);

    List<FieldResponseDetails> findByFarmName(String farmName, String userId);

    List<FieldOwnerSummary> findOwnerSummariesByIds(Collection<Long> fieldIds);

    /** Os talhões ativos do usuário, com a fazenda; o filtro é no banco. */
    List<FieldOwnerSummary> findOwnerSummariesByUser(String userId);

}
