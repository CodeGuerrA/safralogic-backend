package com.safralogic.backend.shared.osiv;

import org.springframework.test.context.TestPropertySource;

/** OSIV desligado: o JSON tem de ser idêntico ao do OSIV ligado, sem LazyInitializationException. */
@TestPropertySource(properties = { "spring.jpa.open-in-view=false",
        "spring.datasource.url=jdbc:h2:mem:osiv-off;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=false;INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON" })
class OsivDisabledEquivalenceTest extends OsivEquivalenceSupport {

    @Override
    boolean osivEnabled() {
        return false;
    }
}
