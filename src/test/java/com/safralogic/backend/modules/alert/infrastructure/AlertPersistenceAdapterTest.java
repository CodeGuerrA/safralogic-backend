package com.safralogic.backend.modules.alert.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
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
    @Autowired private org.springframework.jdbc.core.JdbcTemplate jdbc;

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
    void markRead_onlyTheOwnersUnreadAlert_andNeverRewritesAnAlreadyReadOne() {
        adapter.saveIfAbsent(alert(ana, "r1", LocalDateTime.now()));
        Long id = adapter.findOpenByUserId(ana).get(0).getId();
        LocalDateTime first = LocalDateTime.of(2026, 11, 16, 9, 0);

        assertThat(adapter.markRead(id, bruno, first)).isZero(); // alheio: nada muda
        assertThat(adapter.markRead(id, ana, first)).isEqualTo(1);
        assertThat(adapter.markRead(id, ana, first.plusHours(2))).isZero(); // já lido: não regrava

        assertThat(adapter.findByIdAndUserId(id, ana).orElseThrow().getReadAt()).isEqualTo(first);
    }

    @Test
    void markRead_doesNotBringBackAnAlertResolvedMeanwhile() {
        adapter.saveIfAbsent(alert(ana, "r2", LocalDateTime.now()));
        Long id = adapter.findOpenByUserId(ana).get(0).getId();
        adapter.resolveAll(List.of(id), LocalDateTime.of(2026, 11, 16, 8, 0));

        adapter.markRead(id, ana, LocalDateTime.of(2026, 11, 16, 9, 0));

        // só a coluna read_at mudou: a resolução da rotina continua valendo
        assertThat(adapter.findByIdAndUserId(id, ana).orElseThrow().getResolvedAt())
                .isEqualTo(LocalDateTime.of(2026, 11, 16, 8, 0));
    }

    @Test
    void resolveAll_withMoreIdsThanOneBatch_resolvesAll() {
        for (int i = 0; i < 1005; i++) {
            adapter.saveIfAbsent(alert(ana, "bulk" + i, LocalDateTime.now()));
        }
        List<Long> ids = adapter.findOpenByUserId(ana).stream().map(Alert::getId).toList();

        assertThat(adapter.resolveAll(ids, LocalDateTime.now())).isEqualTo(1005);
        assertThat(adapter.findOpenByUserId(ana)).isEmpty();
    }

    @Test
    void findOpenAfterId_walksTheOpenAlertsByIdInPages() {
        for (int i = 0; i < 5; i++) {
            adapter.saveIfAbsent(alert(ana, "p" + i, LocalDateTime.now()));
        }
        List<Long> mine = adapter.findOpenByUserId(ana).stream().map(Alert::getId).sorted().toList();

        List<Alert> firstPage = adapter.findOpenAfterId(mine.get(0) - 1, 2);
        List<Alert> secondPage = adapter.findOpenAfterId(firstPage.get(1).getId(), 2);

        assertThat(firstPage).extracting(Alert::getId).containsExactly(mine.get(0), mine.get(1));
        assertThat(secondPage).extracting(Alert::getId).startsWith(mine.get(2));
    }

    @Test
    void typeAndSeverity_areStoredAsPlainNames_withoutAnEnumCheckConstraint() {
        // Um valor que o enum ainda não conhece entra no banco: sem CHECK, valor novo de enum não quebra
        // a tabela já criada (ddl-auto=update nunca recria a constraint).
        jdbc.update("""
                INSERT INTO alerts (user_id, type, severity, message, dedupe_key, created_at)
                VALUES (?, 'FUTURE_TYPE', 'EXTREME', 'x', 'K:future', CURRENT_TIMESTAMP)
                """, ana);

        assertThat(jdbc.queryForObject("SELECT type FROM alerts WHERE user_id = ?", String.class, ana))
                .isEqualTo("FUTURE_TYPE");

        adapter.saveIfAbsent(alert(bruno, "K:name", LocalDateTime.now()));
        String name = jdbc.queryForObject("SELECT type FROM alerts WHERE user_id = ?", String.class, bruno);
        assertThat(name).isEqualTo("OVERDUE_OPERATION");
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
        adapter.markRead(newRead.getId(), ana, t.plusHours(1));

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
        adapter.markRead(a.getId(), ana, LocalDateTime.now());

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
