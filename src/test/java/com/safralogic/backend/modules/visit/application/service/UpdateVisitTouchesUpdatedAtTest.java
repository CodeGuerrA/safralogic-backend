package com.safralogic.backend.modules.visit.application.service;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.AgriculturalLibraryRepository;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.entity.AgriculturalLibraryJpaEntity;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.mapper.AgriculturalLibraryPersistenceMapperImpl;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.entity.VisitDiagnosticItem;
import com.safralogic.backend.modules.visit.domain.enums.SeverityLevel;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.infrastructure.repository.VisitRepository;
import com.safralogic.backend.modules.visit.infrastructure.repository.adapter.VisitPersistenceAdapter;
import com.safralogic.backend.modules.visit.infrastructure.repository.adapter.VisitQueryAdapter;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitDiagnosticItemPersistenceMapperImpl;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;

/**
 * F10 do estudo de offline: trocar só os itens diagnósticos da visita tem de mudar updated_at,
 * senão o feed de sincronização não enxerga a alteração. Passa pelo caminho real de gravação.
 */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, IfMatchPrecondition.class, VisitQueryAdapter.class, VisitPersistenceAdapter.class, VisitPersistenceMapperImpl.class,
        VisitDiagnosticItemPersistenceMapperImpl.class, AgriculturalLibraryPersistenceMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class UpdateVisitTouchesUpdatedAtTest {

    @Autowired private VisitQueryAdapter query;
    @Autowired private VisitPersistenceAdapter persistence;
    @Autowired private VisitRepository visitRepository;
    @Autowired private AgriculturalLibraryRepository libraryRepository;
    @Autowired private PlatformTransactionManager transactionManager;

    @Test
    void changingOnlyTheDiagnosticItems_setsUpdatedAt() {
        AgriculturalLibraryJpaEntity newLib = new AgriculturalLibraryJpaEntity();
        newLib.setName("Ferrugem");
        newLib.setType(AgriculturalLibraryType.DISEASE);
        newLib.setUserId("ana");
        AgriculturalLibraryJpaEntity lib = libraryRepository.save(newLib);
        Visit created = persistence.save(Visit.builder().fieldId(7L).cycleId(5L).title("Visita")
                .date(LocalDate.of(2026, 3, 21)).startTime(LocalTime.NOON).userId("ana")
                .status(VisitStatus.OPEN).build());
        assertThat(visitRepository.findById(created.getId()).orElseThrow().getUpdatedAt()).isNull();

        AgriculturalLibrary item = new AgriculturalLibrary();
        item.setId(lib.getId());
        item.setName("Ferrugem");
        item.setType(lib.getType());
        item.setUserId("ana");
        VisitDiagnosticItemsResolver resolver = mock(VisitDiagnosticItemsResolver.class);
        when(resolver.resolve(any(), any())).thenReturn(Set.of(
                VisitDiagnosticItem.builder().agriLibraryId(item.getId()).agriLibraryName(item.getName())
                        .agriLibraryType(item.getType().name()).severity(SeverityLevel.values()[0]).build()));

        UpdateVisitService service = new UpdateVisitService(query, persistence, resolver,
                mock(VisitPhotoSyncService.class));
        // mesmos textos de antes: só os itens mudam
        // O serviço manual não passa pelo proxy: a transação (exigida pela leitura travada) abre aqui.
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> service.execute(
                new UpdateVisitDomainRequest(created.getId(), created.getTitle(), null, null, null, List.of(), null),
                "ana"));

        assertThat(visitRepository.findById(created.getId()).orElseThrow().getUpdatedAt())
                .as("updated_at depois de alterar só os itens").isNotNull();

        // O item volta do banco com o que a visita mostra: id, nome e tipo da biblioteca.
        assertThat(query.findById(created.getId()).orElseThrow().getDiagnosticItems())
                .singleElement()
                .satisfies(saved -> {
                    assertThat(saved.getAgriLibraryId()).isEqualTo(lib.getId());
                    assertThat(saved.getAgriLibraryName()).isEqualTo("Ferrugem");
                    assertThat(saved.getAgriLibraryType()).isEqualTo("DISEASE");
                });
    }
}
