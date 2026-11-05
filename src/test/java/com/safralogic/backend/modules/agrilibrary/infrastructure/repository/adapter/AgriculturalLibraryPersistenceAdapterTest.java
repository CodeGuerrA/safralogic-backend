package com.safralogic.backend.modules.agrilibrary.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import com.safralogic.backend.modules.agrilibrary.application.exception.AgriLibraryBusinessException;
import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.AgriculturalLibraryRepository;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.entity.AgriculturalLibraryJpaEntity;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.mapper.AgriculturalLibraryPersistenceMapper;

@ExtendWith(MockitoExtension.class)
class AgriculturalLibraryPersistenceAdapterTest {

    @Mock
    private AgriculturalLibraryRepository repository;

    @Mock
    private AgriculturalLibraryPersistenceMapper mapper;

    @InjectMocks
    private AgriculturalLibraryPersistenceAdapter adapter;

    @Test
    void should_SaveLibraryItem_when_ValidData() {
        // Arrange
        AgriculturalLibrary library = new AgriculturalLibrary(1L, "Pest A", AgriculturalLibraryType.PEST, "user-1",
                true, null);
        AgriculturalLibraryJpaEntity entity = new AgriculturalLibraryJpaEntity();

        when(mapper.toJpaEntity(library)).thenReturn(entity);
        when(repository.saveAndFlush(entity)).thenReturn(entity);
        when(mapper.toDomainEntity(entity)).thenReturn(library);

        // Act
        AgriculturalLibrary saved = adapter.save(library);

        // Assert
        assertThat(saved).isNotNull();
        verify(repository).saveAndFlush(entity);
    }

    @Test
    void should_ThrowAgriLibraryBusinessException_when_SaveFails() {
        // Arrange
        AgriculturalLibrary library = new AgriculturalLibrary(1L, "Pest A", AgriculturalLibraryType.PEST, "user-1",
                true, null);
        AgriculturalLibraryJpaEntity entity = new AgriculturalLibraryJpaEntity();

        when(mapper.toJpaEntity(library)).thenReturn(entity);
        when(repository.saveAndFlush(entity)).thenThrow(new DataIntegrityViolationException("DB Error"));

        // Act & Assert
        assertThatThrownBy(() -> adapter.save(library))
                .isInstanceOf(AgriLibraryBusinessException.class)
                .hasMessageContaining("Erro ao salvar item na biblioteca");
    }

    @Test
    void should_SaveAllLibraryItems_when_Called() {
        // Arrange
        AgriculturalLibrary library = new AgriculturalLibrary(1L, "Pest A", AgriculturalLibraryType.PEST, "user-1",
                true, null);
        List<AgriculturalLibrary> libraries = List.of(library);
        AgriculturalLibraryJpaEntity entity = new AgriculturalLibraryJpaEntity();
        List<AgriculturalLibraryJpaEntity> entities = List.of(entity);

        when(mapper.toJpaEntity(library)).thenReturn(entity);
        when(repository.saveAll(entities)).thenReturn(entities);
        when(mapper.toDomainEntity(entity)).thenReturn(library);

        // Act
        List<AgriculturalLibrary> saved = adapter.saveAll(libraries);

        // Assert
        assertThat(saved).hasSize(1);
        verify(repository).saveAll(entities);
    }
}
