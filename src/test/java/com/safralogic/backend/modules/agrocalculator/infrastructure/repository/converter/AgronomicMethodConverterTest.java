package com.safralogic.backend.modules.agrocalculator.infrastructure.repository.converter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;

/**
 * O converter substitui o @Enumerated(STRING) para que o Hibernate não gere um
 * CHECK com a lista de métodos: um método novo no enum deixaria de caber no
 * banco já criado (ddl-auto=update não recria a constraint).
 */
class AgronomicMethodConverterTest {

    private final AgronomicMethodConverter converter = new AgronomicMethodConverter();

    @ParameterizedTest
    @EnumSource(AgronomicMethod.class)
    void convert_everyMethod_gravaONomeELeDeVolta(AgronomicMethod method) {
        String column = converter.convertToDatabaseColumn(method);

        assertThat(column).isEqualTo(method.name());
        assertThat(converter.convertToEntityAttribute(column)).isEqualTo(method);
    }

    @Test
    void convertToEntityAttribute_unknownName_lancaIllegalArgument() {
        assertThatThrownBy(() -> converter.convertToEntityAttribute("METODO_INEXISTENTE"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void convert_null_devolveNull() {
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
        assertThat(converter.convertToEntityAttribute(null)).isNull();
    }
}
