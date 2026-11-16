package com.safralogic.backend.modules.field.infrastructure.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldPersistenceMapper;

/** O ponto do talhão atravessa o mapper nos dois sentidos: sem isso ele sumia ao gravar. */
class FieldPersistenceMapperLocationTest {

    private final FieldPersistenceMapper mapper = Mappers.getMapper(FieldPersistenceMapper.class);

    @Test
    void latitudeAndLongitudeSurviveTheRoundTrip() {
        Field field = Field.builder().id(1L).farmId(2L).identification("Gleba A").build();
        field.updateLocation(-13.452134, -56.089201);

        FieldJpaEntity entity = mapper.toJpaEntity(field);
        Field back = mapper.toDomainEntity(entity);

        assertEquals(-13.452134, entity.getLatitude());
        assertEquals(-56.089201, entity.getLongitude());
        assertEquals(-13.452134, back.getLatitude());
        assertEquals(-56.089201, back.getLongitude());
        assertTrue(back.hasLocation());
    }
}
