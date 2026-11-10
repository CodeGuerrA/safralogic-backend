package com.safralogic.backend.modules.agrilibrary.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import java.util.Optional;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.agrilibrary.application.exception.AgriLibraryBusinessException;
import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriLibraryErrorCode;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.AgriculturalLibraryRepository;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.entity.AgriculturalLibraryJpaEntity;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.mapper.AgriculturalLibraryPersistenceMapper;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;

/**
 * Dois envios simultâneos com o mesmo nome passam juntos pela conferência do serviço. Quem barra o segundo
 * é o índice único parcial de docs/sql/2026-11-agri-library-unique-name.sql; o adaptador devolve essa
 * violação como o mesmo 409 da conferência, na criação e na edição.
 */
class AgriLibraryUniqueNameIndexTest {

    private static final String INDEX = "uk_agri_library_user_name_active";

    private final AgriculturalLibraryRepository repository = mock(AgriculturalLibraryRepository.class);
    private final AgriculturalLibraryPersistenceMapper mapper = mock(AgriculturalLibraryPersistenceMapper.class);
    private final AgriculturalLibraryPersistenceAdapter adapter = new AgriculturalLibraryPersistenceAdapter(
            repository, mapper, mock(IfMatchPrecondition.class));

    private AgriculturalLibrary item() {
        AgriculturalLibrary item = new AgriculturalLibrary();
        item.setId(5L);
        item.setName("Ureia");
        item.setUserId("ana");
        return item;
    }

    private void databaseRefuses(String constraintName) {
        when(mapper.toJpaEntity(any())).thenReturn(new AgriculturalLibraryJpaEntity());
        when(repository.lockByIdAndUserId(any(), any())).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("violação",
                new ConstraintViolationException("violação", new SQLException("23505"), constraintName)));
    }

    @Test
    void creatingAnswersConflict_whenTheDatabaseRefusesTheRepeatedName() {
        databaseRefuses(INDEX);

        AgriLibraryBusinessException error = catchThrowableOfType(AgriLibraryBusinessException.class,
                () -> adapter.save(item()));

        assertThat(error.getAgriLibraryErrorCode()).isEqualTo(AgriLibraryErrorCode.AGRILIBRARY_NAME_ALREADY_EXISTS);
        assertThat(error.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void updatingAnswersConflict_whenTheDatabaseRefusesTheRepeatedName() {
        databaseRefuses(INDEX);

        AgriLibraryBusinessException error = catchThrowableOfType(AgriLibraryBusinessException.class,
                () -> adapter.update(item()));

        assertThat(error.getAgriLibraryErrorCode()).isEqualTo(AgriLibraryErrorCode.AGRILIBRARY_NAME_ALREADY_EXISTS);
    }

    @Test
    void anotherViolationOnUpdateStaysAnUpdateFailure() {
        databaseRefuses("fk_qualquer");

        AgriLibraryBusinessException error = catchThrowableOfType(AgriLibraryBusinessException.class,
                () -> adapter.update(item()));

        assertThat(error.getAgriLibraryErrorCode()).isEqualTo(AgriLibraryErrorCode.AGRILIBRARY_UPDATE_FAILED);
    }
}
