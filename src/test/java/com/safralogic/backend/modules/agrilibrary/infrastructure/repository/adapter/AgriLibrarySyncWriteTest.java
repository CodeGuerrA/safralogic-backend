package com.safralogic.backend.modules.agrilibrary.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.safralogic.backend.modules.agrilibrary.application.service.CreateAgriculturalLibraryService;
import com.safralogic.backend.modules.agrilibrary.domain.dto.CreateAgriLibraryDomainRequest;
import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.AgriculturalLibraryRepository;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.mapper.AgriculturalLibraryPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.ClientRequestConflictException;
import com.safralogic.backend.shared.sync.DuplicateClientRequestException;
import com.safralogic.backend.shared.sync.ETags;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;
import com.safralogic.backend.shared.sync.PreconditionFailedException;
import com.safralogic.backend.shared.sync.SyncTestSupport;

/** Escrita do app offline para a biblioteca: idempotência (constraint, dono, conteúdo, concorrência) e If-Match. */
@DataJpaTest
@Import({ AgriculturalLibraryPersistenceAdapter.class, AgriculturalLibraryPersistenceMapperImpl.class,
        IfMatchPrecondition.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AgriLibrarySyncWriteTest {

    private final UUID key = UUID.randomUUID();

    @Autowired private AgriculturalLibraryPersistenceAdapter adapter;
    @Autowired private AgriculturalLibraryRepository repository;

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    private AgriculturalLibrary item(String name, String userId, UUID requestId) {
        AgriculturalLibrary item = new AgriculturalLibrary();
        item.setName(name);
        item.setType(AgriculturalLibraryType.PEST);
        item.setUserId(userId);
        item.setClientRequestId(requestId);
        return item;
    }

    @Test
    void findsTheItemOnlyForTheUserThatSentIt() {
        adapter.save(item("Ferrugem", "ana", key));

        assertThat(adapter.findByUserIdAndClientRequestId("ana", key)).isPresent();
        assertThat(adapter.findByUserIdAndClientRequestId("bruno", key)).isEmpty();
    }

    @Test
    void sameUserSameKey_isRejectedByTheConstraint_otherUserMayReuseTheUuid() {
        adapter.save(item("Ferrugem", "ana", key));

        assertThatThrownBy(() -> adapter.save(item("Outra", "ana", key)))
                .isInstanceOf(DuplicateClientRequestException.class);
        adapter.save(item("Ferrugem", "bruno", key));
        adapter.save(item("Sem chave", "ana", null));
        adapter.save(item("Sem chave 2", "ana", null));

        assertThat(repository.count()).isEqualTo(4);
    }

    @Test
    void sameKeySentConcurrently_createsOneItemAndNeverFails() throws Exception {
        CreateAgriculturalLibraryService service = new CreateAgriculturalLibraryService(adapter, adapter);
        CreateAgriLibraryDomainRequest request = new CreateAgriLibraryDomainRequest("Ferrugem",
                AgriculturalLibraryType.PEST, "ana", key);

        Set<Long> ids = new HashSet<>();
        for (AgriculturalLibrary i : SyncTestSupport.sendConcurrently(240, () -> service.execute(request))) {
            ids.add(i.getId());
        }

        assertThat(ids).hasSize(1);
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void theSameKeyWithAnotherNameIs409() {
        CreateAgriculturalLibraryService service = new CreateAgriculturalLibraryService(adapter, adapter);
        service.execute(new CreateAgriLibraryDomainRequest("Ferrugem", AgriculturalLibraryType.PEST, "ana", key));

        assertThatThrownBy(() -> service.execute(new CreateAgriLibraryDomainRequest("Outro nome",
                AgriculturalLibraryType.PEST, "ana", key))).isInstanceOf(ClientRequestConflictException.class);
    }

    @Test
    void theSavedItemCarriesItsDates_soTheResponseCanSendAnEtag() {
        AgriculturalLibrary saved = adapter.save(item("Ferrugem", "ana", null));

        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(ETags.of(saved.getCreatedAt(), saved.getUpdatedAt())).isPresent();
    }

    // ---------- If-Match ----------

    private static void asRequest(String method, String ifMatch) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, "/api/v1/agricultural-libraries/1");
        if (ifMatch != null) {
            request.addHeader("If-Match", ifMatch);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @Test
    void putWithStaleEtagGets412() {
        AgriculturalLibrary saved = adapter.save(item("Ferrugem", "ana", null));
        String etag0 = ETags.of(saved.getCreatedAt(), saved.getUpdatedAt()).orElseThrow();
        try {
            asRequest("PUT", etag0);
            AgriculturalLibrary first = adapter.findByIdAndUserId(saved.getId(), "ana").orElseThrow();
            first.update("Renomeada", AgriculturalLibraryType.PEST);
            AgriculturalLibrary after = adapter.update(first);
            assertThat(ETags.of(after.getCreatedAt(), after.getUpdatedAt()).orElseThrow()).isNotEqualTo(etag0);

            AgriculturalLibrary second = adapter.findByIdAndUserId(saved.getId(), "ana").orElseThrow();
            second.update("Outra", AgriculturalLibraryType.PEST);
            assertThatThrownBy(() -> adapter.update(second)).isInstanceOf(PreconditionFailedException.class);
            assertThat(adapter.findByIdAndUserId(saved.getId(), "ana").orElseThrow().getName()).isEqualTo("Renomeada");
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }
}
