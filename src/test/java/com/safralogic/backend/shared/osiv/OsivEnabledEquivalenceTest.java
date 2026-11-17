package com.safralogic.backend.shared.osiv;

import org.springframework.test.context.TestPropertySource;

/** Referência: OSIV ligado (o comportamento de hoje, explícito para não depender do padrão). */
@TestPropertySource(properties = { "spring.jpa.open-in-view=true",
        "spring.datasource.url=jdbc:h2:mem:osiv-on;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=false;INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON" })
class OsivEnabledEquivalenceTest extends OsivEquivalenceSupport {

    @Override
    boolean osivEnabled() {
        return true;
    }
}
