package com.safralogic.backend.modules.field.infrastructure.repository.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.farm.infrastructure.repository.FarmRepository;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.application.service.CreateFieldService;
import com.safralogic.backend.modules.field.application.service.RestoreFieldService;
import com.safralogic.backend.modules.field.domain.dto.request.CreateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.infrastructure.repository.FieldRepository;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldMapperDetailsImpl;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.ClientRequestConflictException;
import com.safralogic.backend.shared.sync.DuplicateClientRequestException;
import com.safralogic.backend.shared.sync.ETags;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;
import com.safralogic.backend.shared.sync.PreconditionFailedException;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/** Escrita do app offline para talhão: idempotência, If-Match e restaurar (com posse checada na consulta). */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, FieldPersistenceAdapter.class, FieldQueryAdapter.class, FieldPersistenceMapperImpl.class,
        FieldMapperDetailsImpl.class, IfMatchPrecondition.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class FieldSyncWriteTest {

    private final UUID key = UUID.randomUUID();

    @Autowired private FieldPersistenceAdapter persistence;
    @Autowired private FieldQueryAdapter query;
    @Autowired private FieldRepository repository;
    @Autowired private FarmRepository farmRepository;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;

    private Hierarchy ana;
    private Hierarchy bruno;

    @BeforeEach
    void setup() {
        ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
        bruno = SyncTestSupport.persistHierarchy(em, tm, "bruno");
    }

    private Field field(Long farmId, String createdBy, UUID requestId) {
        return Field.builder().farmId(farmId).identification("T-" + UUID.randomUUID()).area(BigDecimal.ONE)
                .soilType("S").active(true).createdBy(createdBy).clientRequestId(requestId).build();
    }

    private CreateFieldService service(String userId) {
        FarmFindPort farms = mock(FarmFindPort.class);
        when(farms.findById(anyLong(), org.mockito.ArgumentMatchers.eq(userId)))
                .thenAnswer(inv -> Optional.of(Farm.builder().id(inv.getArgument(0)).build()));
        return new CreateFieldService(persistence, farms, query);
    }

    @Test
    void findsTheFieldOnlyForTheUserThatSentIt() {
        persistence.save(field(ana.farmId(), "ana", key));

        assertThat(query.findByCreatorAndClientRequestId("ana", key)).isPresent();
        assertThat(query.findByCreatorAndClientRequestId("bruno", key)).isEmpty();
    }

    @Test
    void sameUserSameKey_isRejectedByTheConstraint_otherUserMayReuseTheUuid() {
        persistence.save(field(ana.farmId(), "ana", key));

        assertThatThrownBy(() -> persistence.save(field(ana.farmId(), "ana", key)))
                .isInstanceOf(DuplicateClientRequestException.class);
        persistence.save(field(bruno.farmId(), "bruno", key));
        persistence.save(field(ana.farmId(), "ana", null));
        persistence.save(field(ana.farmId(), "ana", null));
    }

    @Test
    void sameKeySentConcurrently_createsOneFieldAndNeverFails() throws Exception {
        CreateFieldService service = service("ana");
        CreateFieldDomainRequest request = new CreateFieldDomainRequest(ana.farmId(), "Gleba", BigDecimal.TEN, "Soja",
                "Argiloso", "ana", key);

        Set<Long> ids = new HashSet<>();
        for (Field f : SyncTestSupport.sendConcurrently(240, () -> service.execute(request))) {
            ids.add(f.getId());
        }

        assertThat(ids).hasSize(1);
        assertThat(repository.findByCreatedByAndClientRequestId("ana", key)).isPresent();
    }

    @Test
    void theSameKeyForAnotherFarmIs409() {
        service("ana").execute(new CreateFieldDomainRequest(ana.farmId(), "A", BigDecimal.ONE, null, "S", "ana", key));
        Hierarchy anaSecond = SyncTestSupport.persistHierarchy(em, tm, "ana");

        assertThatThrownBy(() -> service("ana").execute(new CreateFieldDomainRequest(anaSecond.farmId(), "B",
                BigDecimal.ONE, null, "S", "ana", key))).isInstanceOf(ClientRequestConflictException.class);
    }

    // ---------- If-Match ----------

    private static void asRequest(String method, String ifMatch) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, "/api/v1/fields/1");
        if (ifMatch != null) {
            request.addHeader("If-Match", ifMatch);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @Test
    void putWithStaleEtagGets412() {
        Field saved = persistence.save(field(ana.farmId(), "ana", null));
        String etag0 = ETags.of(saved.getCreatedAt(), saved.getUpdatedAt()).orElseThrow();
        try {
            asRequest("PUT", etag0);
            Field first = query.findById(saved.getId()).orElseThrow();
            first.update("Renomeado", first.getArea(), first.getCurrentCrop(), first.getSoilType());
            Field after = persistence.update(first);
            assertThat(ETags.of(after.getCreatedAt(), after.getUpdatedAt()).orElseThrow()).isNotEqualTo(etag0);

            Field second = query.findById(saved.getId()).orElseThrow();
            second.update("Outro", second.getArea(), second.getCurrentCrop(), second.getSoilType());
            assertThatThrownBy(() -> persistence.update(second)).isInstanceOf(PreconditionFailedException.class);
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }

    // ---------- Restaurar ----------

    private void softDelete(Long fieldId) {
        Field f = query.findById(fieldId).orElseThrow();
        f.deactivate();
        persistence.save(f);
    }

    @Test
    void theOwnerRestoresAnExcludedField_andItComesBackActiveWithANewVersion() {
        Field saved = persistence.save(field(ana.farmId(), "ana", null));
        softDelete(saved.getId());
        assertThat(query.findById(saved.getId())).isEmpty();

        Field restored = persistence.restore(saved.getId(), "ana").orElseThrow();

        assertThat(restored.isActive()).isTrue();
        assertThat(restored.getDeactivatedAt()).isNull();
        assertThat(restored.getUpdatedAt()).isNotNull(); // entra no feed de mudanças
        assertThat(query.findById(saved.getId())).isPresent();
    }

    @Test
    void anotherUserCannotRestoreOrEvenTellThatTheFieldExists() {
        Field saved = persistence.save(field(ana.farmId(), "ana", null));
        softDelete(saved.getId());

        assertThat(persistence.restore(saved.getId(), "bruno")).isEmpty();
        assertThat(query.findById(saved.getId())).isEmpty(); // continua excluído

        assertThatThrownBy(() -> new RestoreFieldService(query, mock(FarmFindPort.class), persistence)
                .execute(saved.getId(), "bruno")).isInstanceOf(FieldNotFoundException.class);
    }

    @Test
    void aFieldOfAnExcludedFarmDoesNotComeBack() {
        Field saved = persistence.save(field(ana.farmId(), "ana", null));
        softDelete(saved.getId());
        new org.springframework.transaction.support.TransactionTemplate(tm).executeWithoutResult(s -> {
            var farm = farmRepository.findById(ana.farmId()).orElseThrow();
            farm.setActive(false);
            farmRepository.saveAndFlush(farm);
        });

        assertThat(persistence.restore(saved.getId(), "ana")).isEmpty();
    }

    @Test
    void restoringAnActiveFieldIsIdempotent_butOnlyForItsOwner() {
        Field saved = persistence.save(field(ana.farmId(), "ana", null));
        FarmFindPort farms = mock(FarmFindPort.class);
        when(farms.findById(saved.getFarmId(), "ana")).thenReturn(Optional.of(Farm.builder().id(saved.getFarmId()).build()));
        when(farms.findById(saved.getFarmId(), "bruno")).thenReturn(Optional.empty());
        RestoreFieldService service = new RestoreFieldService(query, farms, persistence);

        assertThat(service.execute(saved.getId(), "ana").getId()).isEqualTo(saved.getId());
        assertThatThrownBy(() -> service.execute(saved.getId(), "bruno"))
                .isInstanceOf(FieldNotFoundException.class);
    }
}
