package com.safralogic.backend.modules.agrilibrary.application.service;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import java.util.Collections;
import java.util.List;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;
import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.agrilibrary.domain.port.SaveAgriLibraryPort;

/**
 * Testes unitários para {@link DeactivateLibrariesByUserIdService}.
 *
 * <p>
 * Cobre os cenários:
 * <ul>
 * <li>Happy path: bibliotecas encontradas são inativadas em batch</li>
 * <li>Edge case: nenhuma biblioteca encontrada — saveAll não deve ser
 * chamado</li>
 * <li>Comportamento: soft delete aplicado em todas as entidades antes do
 * saveAll</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class DeactivateLibrariesByUserIdServiceTest {

    @Mock
    private FindAgriLibraryPort findPort;

    @Mock
    private SaveAgriLibraryPort savePort;

    @InjectMocks
    private DeactivateLibrariesByUserIdService service;

    /**
     * Cenário: usuário com bibliotecas ativas.
     * Deve inativar todas em batch via saveAll.
     */
    @Test
    void should_DeactivateAllLibrariesInBatch_when_UserHasActiveLibraries() {
        // Arrange
        String userId = "user-uuid-001";
        AgriculturalLibrary lib1 = buildLibrary(1L, userId);
        AgriculturalLibrary lib2 = buildLibrary(2L, userId);
        when(findPort.findByUserId(userId)).thenReturn(List.of(lib1, lib2));
        when(savePort.saveAll(anyList())).thenReturn(List.of(lib1, lib2));

        // Act
        service.execute(userId);

        // Assert — saveAll deve ser chamado uma vez com a lista completa
        verify(findPort).findByUserId(userId);
        verify(savePort).saveAll(anyList());
    }

    /**
     * Cenário: usuário sem bibliotecas.
     * Não deve chamar saveAll nem save individual.
     */
    @Test
    void should_SkipSaveAll_when_UserHasNoLibraries() {
        // Arrange
        String userId = "user-sem-bibliotecas";
        when(findPort.findByUserId(anyString())).thenReturn(Collections.emptyList());

        // Act
        service.execute(userId);

        // Assert
        verify(savePort, never()).saveAll(anyList());
        verify(savePort, never()).save(org.mockito.ArgumentMatchers.any());
    }

    /**
     * Cenário: verifica que o soft delete é aplicado em todas as bibliotecas antes
     * do saveAll.
     */
    @Test
    void should_MarkAllLibrariesAsInactive_when_DeactivatingByUserId() {
        // Arrange
        String userId = "user-uuid-003";
        AgriculturalLibrary lib = buildLibrary(1L, userId);
        when(findPort.findByUserId(userId)).thenReturn(List.of(lib));
        when(savePort.saveAll(anyList())).thenReturn(List.of(lib));

        // Act
        service.execute(userId);

        // Assert — biblioteca deve estar inativa após o deactivate()
        Assertions.assertThat(lib.isActive()).isFalse();
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    /**
     * Constrói uma {@link AgriculturalLibrary} ativa para uso nos testes.
     * Usa o construtor completo pois a entidade não possui @Builder.
     */
    private AgriculturalLibrary buildLibrary(Long id, String userId) {
        // new AgriculturalLibrary(id, name, type, userId, active, deactivatedAt)
        return new AgriculturalLibrary(id, "Defensivo X", AgriculturalLibraryType.PEST, userId, true, null);
    }
}
