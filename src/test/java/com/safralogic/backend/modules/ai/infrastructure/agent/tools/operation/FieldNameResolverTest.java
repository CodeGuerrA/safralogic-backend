package com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.farm.application.facade.FarmReader;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.application.facade.FieldLister;

@ExtendWith(MockitoExtension.class)
class FieldNameResolverTest {

    @Mock
    private FieldLister fieldLister;
    @Mock
    private FarmReader farmReader;

    @InjectMocks
    private FieldNameResolver resolver;

    private static Field field(long id, String name) {
        return Field.builder().id(id).farmId(1L).identification(name).build();
    }

    private void userHas(Field... fields) {
        when(fieldLister.listFields("kc-dono")).thenReturn(List.of(fields));
    }

    @Test
    void exactName_winsOverLongerNamesThatContainIt() {
        userHas(field(10, "Talhão 10"), field(1, "Talhão 1"), field(11, "Talhão 11"));

        FieldNameResolver.Resolution result = resolver.resolve("kc-dono", "talhão 1");

        assertThat(result.found()).isTrue();
        assertThat(result.field().getId()).isEqualTo(1L);
    }

    /** O modelo corrige "Talhao" para "Talhão": o acento não pode fazer o talhão sumir. */
    @Test
    void accents_doNotMatter_inEitherDirection() {
        userHas(field(7, "Talhao Guerra"), field(8, "Talhão Sede"), field(9, "Talhão 01"));

        assertThat(resolver.resolve("kc-dono", "Talhão Guerra").field().getId()).isEqualTo(7L);
        assertThat(resolver.resolve("kc-dono", "talhao sede").field().getId()).isEqualTo(8L);
        assertThat(resolver.resolve("kc-dono", "guérra").field().getId()).isEqualTo(7L);
    }

    /** O modelo às vezes repassa o nome com as aspas do botão: elas não podem fazer o talhão sumir (laço). */
    @Test
    void quotesAroundTheName_doNotMatter() {
        userHas(field(7, "Talhao Guerra"), field(8, "Talhão Sede"));

        assertThat(resolver.resolve("kc-dono", "\"Talhao Guerra\"").field().getId()).isEqualTo(7L);
        assertThat(resolver.resolve("kc-dono", "“Talhão Guerra”").field().getId()).isEqualTo(7L);
        assertThat(resolver.resolve("kc-dono", "talhão \"Talhao Guerra\"").field().getId()).isEqualTo(7L);
        assertThat(resolver.resolve("kc-dono", "'Talhão Sede'").field().getId()).isEqualTo(8L);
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

    @Test
    void sameNameInTwoFarms_offersLabelsWithTheFarm_andTheClickedLabelPicksTheRightField() {
        Field boaVista = Field.builder().id(1L).farmId(10L).identification("Talhão 1").build();
        Field esperanca = Field.builder().id(2L).farmId(20L).identification("Talhão 1").build();
        userHas(boaVista, esperanca);
        when(farmReader.findFarmById(10L, "kc-dono")).thenReturn(Farm.builder().id(10L).name("Boa Vista").build());
        when(farmReader.findFarmById(20L, "kc-dono")).thenReturn(Farm.builder().id(20L).name("Esperança").build());

        FieldNameResolver.Resolution first = resolver.resolve("kc-dono", "Talhão 1");

        assertThat(first.found()).isFalse();
        assertThat(first.candidates()).containsExactly("Talhão 1, fazenda Boa Vista", "Talhão 1, fazenda Esperança");

        // O clique devolve o rótulo como texto: resolve direto, sem voltar à mesma lista.
        FieldNameResolver.Resolution clicked = resolver.resolve("kc-dono", first.candidates().get(1));

        assertThat(clicked.found()).isTrue();
        assertThat(clicked.field().getId()).isEqualTo(2L);
        assertThat(resolver.labelOf("kc-dono", esperanca)).isEqualTo("Talhão 1, fazenda Esperança");
    }

    @Test
    void uniqueNames_keepTheShortLabel() {
        userHas(field(10, "Talhão 10"), field(11, "Talhão 11"));

        FieldNameResolver.Resolution result = resolver.resolve("kc-dono", "Talhão 1");

        assertThat(result.candidates()).containsExactly("Talhão 10", "Talhão 11");
    }

    @Test
    void twoFieldsWithTheSameNameInTheSameFarm_areToldApartByTheArea_andNeverByAnEmptyLabel() {
        Field small = Field.builder().id(1L).farmId(10L).identification("Talhão 1")
                .area(new java.math.BigDecimal("10.0000")).build();
        Field big = Field.builder().id(2L).farmId(10L).identification("Talhão 1")
                .area(new java.math.BigDecimal("12.5000")).build();
        userHas(small, big);
        when(farmReader.findFarmById(10L, "kc-dono")).thenReturn(Farm.builder().id(10L).name("Boa Vista").build());

        FieldNameResolver.Resolution first = resolver.resolve("kc-dono", "Talhão 1");

        assertThat(first.candidates()).containsExactly("Talhão 1, fazenda Boa Vista, área 10 ha",
                "Talhão 1, fazenda Boa Vista, área 12,5 ha");
        assertThat(resolver.resolve("kc-dono", first.candidates().get(1)).field().getId()).isEqualTo(2L);
    }

    @Test
    void whenTheFarmCannotBeRead_theLabelStillTellsTheFieldsApart_notEmpty() {
        userHas(Field.builder().id(1L).farmId(10L).identification("Talhão 1").build(),
                Field.builder().id(2L).farmId(11L).identification("Talhão 1").build());
        when(farmReader.findFarmById(any(), eq("kc-dono"))).thenThrow(new IllegalStateException("sem acesso"));

        FieldNameResolver.Resolution first = resolver.resolve("kc-dono", "Talhão 1");

        assertThat(first.candidates()).containsExactly("Talhão 1, 1º da lista", "Talhão 1, 2º da lista");
        assertThat(resolver.resolve("kc-dono", "Talhão 1, 2º da lista").field().getId()).isEqualTo(2L);
    }

    @Test
    void aForgedLabelWithAFarmThatIsNotTheOwners_reachesNothing() {
        userHas(Field.builder().id(1L).farmId(10L).identification("Talhão 1").build());

        FieldNameResolver.Resolution forged = resolver.resolve("kc-dono", "Talhão 1, fazenda Alheia");

        assertThat(forged.found()).isFalse();
    }

    @Test
    void farmNameOf_readsTheFarmOfTheFieldForItsOwner() {
        when(farmReader.findFarmById(10L, "kc-dono")).thenReturn(Farm.builder().id(10L).name("Esperança").build());

        assertThat(resolver.farmNameOf("kc-dono", Field.builder().id(1L).farmId(10L).build()))
                .contains("Esperança");
    }

    @Test
    void farmNameOf_farmUnreadableOrMissing_isEmpty() {
        when(farmReader.findFarmById(10L, "kc-dono")).thenThrow(new IllegalStateException("sem acesso"));

        assertThat(resolver.farmNameOf("kc-dono", Field.builder().id(1L).farmId(10L).build())).isEmpty();
        assertThat(resolver.farmNameOf("kc-dono", Field.builder().id(2L).build())).isEqualTo(Optional.empty());
    }
    // ---------- nome ausente ou em branco

    private static List<Field> fields(int count) {
        return java.util.stream.IntStream.rangeClosed(1, count)
                .mapToObj(i -> field(i, "Talhão " + String.format("%02d", i))).toList();
    }

    @Test
    void resolve_blankNameWithOneField_usesIt() {
        userHas(field(5, "Talhão Norte"));

        FieldNameResolver.Resolution result = resolver.resolve("kc-dono", "   ");

        assertThat(result.found()).isTrue();
        assertThat(result.field().getId()).isEqualTo(5L);
    }

    @Test
    void resolve_nullNameWithThreeFields_asksWhichOneWithThreeCandidates() {
        when(fieldLister.listFields("kc-dono")).thenReturn(fields(3));

        FieldNameResolver.Resolution result = resolver.resolve("kc-dono", null);

        assertThat(result.found()).isFalse();
        assertThat(result.message()).isEqualTo("Qual talhão você quer usar?");
        assertThat(result.candidates()).containsExactly("Talhão 01", "Talhão 02", "Talhão 03");
    }

    @Test
    void resolve_blankNameWithTwelveFields_offersAtMostTen() {
        when(fieldLister.listFields("kc-dono")).thenReturn(fields(12));

        FieldNameResolver.Resolution result = resolver.resolve("kc-dono", "");

        assertThat(result.found()).isFalse();
        assertThat(result.candidates()).hasSize(com.safralogic.backend.modules.ai.infrastructure.agent.tools.Choices.MAX_SUGGESTIONS);
    }

    @Test
    void resolve_blankNameWithoutFields_onlyTheNotice() {
        when(fieldLister.listFields("kc-dono")).thenReturn(List.of());

        FieldNameResolver.Resolution result = resolver.resolve("kc-dono", " ");

        assertThat(result.found()).isFalse();
        assertThat(result.candidates()).isEmpty();
        assertThat(result.message()).isEqualTo("Você não tem nenhum talhão cadastrado.");
    }
}
