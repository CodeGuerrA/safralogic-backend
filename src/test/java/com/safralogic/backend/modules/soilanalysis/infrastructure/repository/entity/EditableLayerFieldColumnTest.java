package com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.safralogic.backend.modules.soilanalysis.domain.enums.EditableLayerField;

import jakarta.persistence.Column;

/**
 * A revisão recusa o que a coluna não guarda exatamente (EditableLayerField).
 * Se alguém mudar a precisão de uma coluna sem mudar o enum, o banco voltaria a
 * arredondar em silêncio — este teste pega a diferença.
 */
class EditableLayerFieldColumnTest {

    private static String javaFieldOf(EditableLayerField field) {
        String[] parts = field.name().toLowerCase(Locale.ROOT).split("_");
        StringBuilder name = new StringBuilder(parts[0]);
        for (int i = 1; i < parts.length; i++) {
            name.append(Character.toUpperCase(parts[i].charAt(0))).append(parts[i].substring(1));
        }
        return name.toString();
    }

    @ParameterizedTest
    @EnumSource(EditableLayerField.class)
    void precisionAndScale_matchTheColumn(EditableLayerField field) throws NoSuchFieldException {
        Column column = SoilAnalysisLayerJpaEntity.class.getDeclaredField(javaFieldOf(field))
                .getAnnotation(Column.class);

        assertThat(field.precision()).as("precisão de %s", field).isEqualTo(column.precision());
        assertThat(field.scale()).as("escala de %s", field).isEqualTo(column.scale());
    }
}
