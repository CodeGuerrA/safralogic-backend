package com.safralogic.backend.modules.user.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

/** O pedido é um por usuário: pedir de novo renova a data, e um usuário nunca enxerga o pedido de outro. */
@DataJpaTest
@Import(RemoteWipePersistenceAdapter.class)
class RemoteWipePersistenceAdapterTest {

    @Autowired private RemoteWipePersistenceAdapter adapter;

    @Test
    void recordsAndReadsTheLatestRequest_perUser() {
        Instant first = Instant.parse("2026-11-05T12:00:00Z");
        adapter.request("kc-ana", first);

        assertThat(adapter.latestRequest("kc-ana")).contains(first);
        assertThat(adapter.latestRequest("kc-bruno")).isEmpty();
    }

    @Test
    void askingAgainRenewsTheDateInsteadOfAddingARow() {
        adapter.request("kc-ana", Instant.parse("2026-11-05T12:00:00Z"));
        Instant second = Instant.parse("2026-11-06T08:30:00Z");

        adapter.request("kc-ana", second);

        assertThat(adapter.latestRequest("kc-ana")).contains(second);
    }
}
