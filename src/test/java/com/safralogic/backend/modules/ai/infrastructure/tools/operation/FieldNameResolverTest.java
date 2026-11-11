package com.safralogic.backend.modules.ai.infrastructure.tools.operation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;

@ExtendWith(MockitoExtension.class)
class FieldNameResolverTest {

    @Mock
    private FieldModuleFacade fieldFacade;

    @InjectMocks
    private FieldNameResolver resolver;

    private static Field field(long id, String name) {
        return Field.builder().id(id).farmId(1L).identification(name).build();
    }

    private void userHas(Field... fields) {
        when(fieldFacade.listFields(eq(null), eq("kc-dono"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(fields)));
    }

    @Test
    void exactName_winsOverLongerNamesThatContainIt() {
        userHas(field(10, "Talhão 10"), field(1, "Talhão 1"), field(11, "Talhão 11"));

        FieldNameResolver.Resolution result = resolver.resolve("kc-dono", "talhão 1");

        assertThat(result.found()).isTrue();
        assertThat(result.field().getId()).isEqualTo(1L);
    }

    @Test
    void partialName_withASingleMatch_isAccepted() {
        userHas(field(5, "Talhão Norte"), field(6, "Sede"));

        FieldNameResolver.Resolution result = resolver.resolve("kc-dono", "norte");

        assertThat(result.field().getId()).isEqualTo(5L);
    }

    @Test
    void severalMatchesWithoutExactName_asksToChoose_andPicksNone() {
        userHas(field(10, "Talhão 10"), field(11, "Talhão 11"));

        FieldNameResolver.Resolution result = resolver.resolve("kc-dono", "Talhão 1");

        assertThat(result.found()).isFalse();
        assertThat(result.message()).contains("Múltiplos talhões", "Talhão 10", "Talhão 11");
    }

    @Test
    void sameExactNameInTwoFarms_asksToChoose() {
        userHas(field(1, "Talhão 1"), field(2, "Talhão 1"));

        FieldNameResolver.Resolution result = resolver.resolve("kc-dono", "Talhão 1");

        assertThat(result.found()).isFalse();
        assertThat(result.message()).contains("Múltiplos talhões");
    }

    @Test
    void noMatch_saysNotFound() {
        userHas(field(1, "Talhão 1"));

        FieldNameResolver.Resolution result = resolver.resolve("kc-dono", "Pivô");

        assertThat(result.found()).isFalse();
        assertThat(result.message()).contains("não encontrado");
    }
}
