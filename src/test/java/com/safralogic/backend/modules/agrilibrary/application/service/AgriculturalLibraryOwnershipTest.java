package com.safralogic.backend.modules.agrilibrary.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.agrilibrary.application.exception.AgriLibraryNotFoundException;
import com.safralogic.backend.modules.agrilibrary.domain.dto.UpdateAgriLibraryDomainRequest;
import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;
import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.agrilibrary.domain.port.ListAgriLibraryPort;
import com.safralogic.backend.modules.agrilibrary.domain.port.UpdateAgriLibraryPort;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

/**
 * A biblioteca é por usuário: buscar, atualizar e listar sempre perguntam pelo dono. O item de outro usuário
 * é "não encontrado" (404), sem revelar que existe, e nada é gravado.
 */
class AgriculturalLibraryOwnershipTest {

    private final FindAgriLibraryPort findPort = mock(FindAgriLibraryPort.class);
    private final UpdateAgriLibraryPort updatePort = mock(UpdateAgriLibraryPort.class);
    private final ListAgriLibraryPort listPort = mock(ListAgriLibraryPort.class);

    private final FindAgriculturalLibraryService find = new FindAgriculturalLibraryService(findPort);
    private final UpdateAgriculturalLibraryService update = new UpdateAgriculturalLibraryService(find, updatePort,
            findPort);

    private static AgriculturalLibrary item(Long id, String name) {
        AgriculturalLibrary item = new AgriculturalLibrary();
        item.setId(id);
        item.setName(name);
        item.setType(AgriculturalLibraryType.DISEASE);
        item.setUserId("kc-dono");
        return item;
    }

    @Test
    void find_ofTheUsersItem_returnsIt() {
        AgriculturalLibrary mine = item(1L, "Ferrugem");
        when(findPort.findByIdAndUserId(1L, "kc-dono")).thenReturn(Optional.of(mine));

        assertThat(find.execute(1L, "kc-dono")).isSameAs(mine);
    }

    @Test
    void find_ofAnotherUsersItem_isNotFound() {
        when(findPort.findByIdAndUserId(1L, "kc-outro")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> find.execute(1L, "kc-outro"))
                .isInstanceOfSatisfying(AgriLibraryNotFoundException.class,
                        e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void update_ofAnotherUsersItem_isNotFound_andSavesNothing() {
        when(findPort.findByIdAndUserId(1L, "kc-outro")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> update.execute(
                new UpdateAgriLibraryDomainRequest(1L, "Novo nome", AgriculturalLibraryType.PEST, "kc-outro")))
                .isInstanceOf(AgriLibraryNotFoundException.class);

        verify(updatePort, never()).update(any());
    }

    @Test
    void update_ofTheUsersItem_changesNameAndType() {
        AgriculturalLibrary mine = item(1L, "Ferrugem");
        when(findPort.findByIdAndUserId(1L, "kc-dono")).thenReturn(Optional.of(mine));
        when(findPort.existsActiveByName("kc-dono", "Lagarta", 1L)).thenReturn(false);
        when(updatePort.update(any())).thenAnswer(i -> i.getArgument(0));

        AgriculturalLibrary updated = update.execute(
                new UpdateAgriLibraryDomainRequest(1L, "Lagarta", AgriculturalLibraryType.PEST, "kc-dono"));

        assertThat(updated.getName()).isEqualTo("Lagarta");
        assertThat(updated.getType()).isEqualTo(AgriculturalLibraryType.PEST);
        assertThat(updated.getUserId()).isEqualTo("kc-dono");
    }

    @Test
    void list_alwaysFiltersByTheUser() {
        Pageable page = PageRequest.of(0, 20);
        AgriculturalLibrary ferrugem = item(1L, "Ferrugem");
        when(listPort.search("kc-dono", AgriculturalLibraryType.DISEASE, "ferr", new PageQuery(0, 20, List.of())))
                .thenReturn(new PageResult<>(List.of(ferrugem), 1));

        Page<AgriculturalLibrary> result = new ListAgriculturalLibraryService(listPort)
                .execute("kc-dono", AgriculturalLibraryType.DISEASE, "ferr", page);

        assertThat(result.getContent()).containsExactly(ferrugem);
        assertThat(result.getTotalElements()).isEqualTo(1);
    }
}
