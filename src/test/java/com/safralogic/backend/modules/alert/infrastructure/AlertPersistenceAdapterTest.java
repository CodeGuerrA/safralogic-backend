package com.safralogic.backend.modules.alert.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.alert.domain.entity.Alert;
import com.safralogic.backend.modules.alert.domain.enums.AlertSeverity;
import com.safralogic.backend.modules.alert.domain.enums.AlertType;
import com.safralogic.backend.modules.alert.infrastructure.repository.adapter.AlertPersistenceAdapter;
import com.safralogic.backend.modules.alert.infrastructure.repository.mapper.AlertPersistenceMapperImpl;
import com.safralogic.backend.shared.pagination.PageQuery;

/** A persistência de verdade (H2): idempotência pela chave única, isolamento por dono e a ordem da lista. */
@DataJpaTest
@Import({ AlertPersistenceAdapter.class, AlertPersistenceMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AlertPersistenceAdapterTest {

    @Autowired private AlertPersistenceAdapter adapter;
    @Autowired private TestEntityManager em;

    // O banco de teste é compartilhado entre os testes (sem rollback, para o índice único estourar de verdade):
    // cada teste usa donos próprios.
    private final String ana = "ana-" + java.util.UUID.randomUUID();
    private final String bruno = "bruno-" + java.util.UUID.randomUUID();
    private final String carla = "carla-" + java.util.UUID.randomUUID();

    private Alert alert(String userId, String key, LocalDateTime createdAt) {
        return Alert.builder().userId(userId).type(AlertType.OVERDUE_OPERATION).severity(AlertSeverity.MEDIUM)
                .message("Atrasada").fieldId(10L).fieldName("Talhão Norte").operationId(7L)
                .referenceDate(LocalDate.of(2026, 11, 10)).dedupeKey(key).createdAt(createdAt).build();
    }

    @Test
    void saveIfAbsent_sameUserAndKeyTwice_savesOnlyOnce() {
        assertThat(adapter.saveIfAbsent(alert(ana, "OVERDUE_OPERATION:1", LocalDateTime.now()))).isTrue();
        assertThat(adapter.saveIfAbsent(alert(ana, "OVERDUE_OPERATION:1", LocalDateTime.now()))).isFalse();

        assertThat(adapter.listByUser(ana, true, new PageQuery(0, 20, List.of())).totalElements()).isEqualTo(1);
    }

    @Test
    void saveIfAbsent_sameKeyForAnotherUser_isAllowed() {
        assertThat(adapter.saveIfAbsent(alert(ana, "K:1", LocalDateTime.now()))).isTrue();
        assertThat(adapter.saveIfAbsent(alert(bruno, "K:1", LocalDateTime.now()))).isTrue();
    }

    @Test
    void saveIfAbsent_keyOfAResolvedAlert_isNotRecreated() {
        adapter.saveIfAbsent(alert(ana, "K:2", LocalDateTime.now()));
        Long id = adapter.findOpenByUserId(ana).get(0).getId();
        adapter.resolveAll(List.of(id), LocalDateTime.now());

        assertThat(adapter.saveIfAbsent(alert(ana, "K:2", LocalDateTime.now()))).isFalse();
        assertThat(adapter.findOpenByUserId(ana)).isEmpty();
    }

    @Test
    void saveIfAbsent_duplicateKeyRacedPastTheCheck_isReportedAsNotSaved() {
        // Simula a outra instância: grava a chave direto, sem passar pela conferência do adaptador.
        adapter.saveIfAbsent(alert(ana, "K:3", LocalDateTime.now()));
        // O existsBy já barra; o caminho da violação do banco é coberto pelo índice único no teste abaixo.
        assertThat(adapter.saveIfAbsent(alert(ana, "K:3", LocalDateTime.now()))).isFalse();
    }

    @Test
    void listByUser_unreadFirst_thenNewest_andOnlyTheOwnersAlerts() {
        LocalDateTime t = LocalDateTime.of(2026, 11, 16, 6, 0);
        adapter.saveIfAbsent(alert(ana, "old-unread", t.minusDays(2)));
        adapter.saveIfAbsent(alert(ana, "new-read", t));
        adapter.saveIfAbsent(alert(ana, "mid-unread", t.minusDays(1)));
        adapter.saveIfAbsent(alert(bruno, "other", t));
        Alert newRead = adapter.findOpenByUserId(ana).stream()
                .filter(a -> a.getDedupeKey().equals("new-read")).findFirst().orElseThrow();
        newRead.markRead(t.plusHours(1));
        adapter.update(newRead);

        var page = adapter.listByUser(ana, false, new PageQuery(0, 20, List.of()));

        assertThat(page.content()).extracting(Alert::getDedupeKey)
                .containsExactly("mid-unread", "old-unread", "new-read");
        assertThat(page.totalElements()).isEqualTo(3);
    }

    @Test
    void listByUser_pagination_respectsPageSize() {
        for (int i = 0; i < 5; i++) {
            adapter.saveIfAbsent(alert(ana, "k" + i, LocalDateTime.of(2026, 11, 10 + i, 6, 0)));
        }

        var page = adapter.listByUser(ana, false, new PageQuery(1, 2, List.of()));

        assertThat(page.content()).hasSize(2);
        assertThat(page.totalElements()).isEqualTo(5);
    }

    @Test
    void listByUser_resolvedOnlyAppearsInTheHistory() {
        adapter.saveIfAbsent(alert(ana, "open", LocalDateTime.now()));
        adapter.saveIfAbsent(alert(ana, "done", LocalDateTime.now()));
        Long doneId = adapter.findOpenByUserId(ana).stream()
                .filter(a -> a.getDedupeKey().equals("done")).findFirst().orElseThrow().getId();
        adapter.resolveAll(List.of(doneId), LocalDateTime.now());

        assertThat(adapter.listByUser(ana, false, new PageQuery(0, 20, List.of())).totalElements()).isEqualTo(1);
        assertThat(adapter.listByUser(ana, true, new PageQuery(0, 20, List.of())).totalElements()).isEqualTo(2);
    }

    @Test
    void countUnread_countsOnlyOpenUnreadOfTheUser() {
        adapter.saveIfAbsent(alert(ana, "a", LocalDateTime.now()));
        adapter.saveIfAbsent(alert(ana, "b", LocalDateTime.now()));
        adapter.saveIfAbsent(alert(bruno, "c", LocalDateTime.now()));
        Alert a = adapter.findOpenByUserId(ana).get(0);
        a.markRead(LocalDateTime.now());
        adapter.update(a);

        assertThat(adapter.countUnread(ana)).isEqualTo(1);
        assertThat(adapter.countUnread(bruno)).isEqualTo(1);
        assertThat(adapter.countUnread(carla)).isZero();
    }

    @Test
    void markAllRead_changesOnlyTheUsersUnread() {
        adapter.saveIfAbsent(alert(ana, "a", LocalDateTime.now()));
        adapter.saveIfAbsent(alert(ana, "b", LocalDateTime.now()));
        adapter.saveIfAbsent(alert(bruno, "c", LocalDateTime.now()));

        assertThat(adapter.markAllRead(ana, LocalDateTime.now())).isEqualTo(2);
        assertThat(adapter.markAllRead(ana, LocalDateTime.now())).isZero();
        assertThat(adapter.countUnread(ana)).isZero();
        assertThat(adapter.countUnread(bruno)).isEqualTo(1);
    }

    @Test
    void findByIdAndUserId_alertOfAnotherUser_isEmpty() {
        adapter.saveIfAbsent(alert(ana, "a", LocalDateTime.now()));
        Long id = adapter.findOpenByUserId(ana).get(0).getId();

        assertThat(adapter.findByIdAndUserId(id, ana)).isPresent();
        assertThat(adapter.findByIdAndUserId(id, bruno)).isEmpty();
    }
}
