package com.safralogic.backend.modules.sync.infrastructure.feed;

import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

/** Traz os beans do módulo sync (feed, loaders, serviços) para um teste de fatia JPA. */
@Configuration
@ComponentScan("com.safralogic.backend.modules.sync")
class SyncScan {
}
