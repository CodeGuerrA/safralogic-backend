package com.safralogic.backend.modules.field.domain.port;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.field.domain.dto.response.FieldResponseDetails;
import com.safralogic.backend.modules.field.domain.entity.Field;

/**
 * Port de Saída: Listar Fields (Talhões).
 */
public interface FieldListPort {
    Page<Field> findAll(Long farmId, String userId, Pageable pageable);

    List<FieldResponseDetails> findByFarmName(String farmName, String userId);

}
