package com.safralogic.backend.modules.zarc.infrastructure.scheduler;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.zarc.application.service.ImportZarcService;

import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Dispara a importação do ZARC: toda semana (o MAPA republica a tábua semanalmente) e, se configurado, ao subir
 * com a tabela vazia. Tudo desligado por padrão: ver {@link ZarcImportProperties}.
 *
 * O agendador do Spring Boot tem uma thread só (spring.task.scheduling.pool.size=1), compartilhada com os outros
 * jobs (alertas, limpeza de sincronização, relatórios interrompidos). A carga leva minutos, então o @Scheduled só
 * entrega o trabalho a um executor próprio do ZARC e volta na hora; assim a carga nunca segura os outros jobs. O
 * executor tem uma thread, o que também serializa disparos seguidos.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ZarcImportScheduler {

    private final ImportZarcService importService;
    private final ZarcImportProperties properties;

    private final ExecutorService executor = Executors.newSingleThreadExecutor(
            runnable -> Thread.ofPlatform().name("zarc-import").daemon().unstarted(runnable));

    // O agendamento é a propriedade zarc.import-cron (padrão: domingo, 3h); o padrão fica só aqui.
    @Scheduled(cron = "${zarc.import-cron:0 0 3 * * SUN}", zone = "America/Sao_Paulo")
    public void importWeekly() {
        if (properties.importEnabled()) {
            log.info("context=zarcImport, trigger=weekly");
            dispatch();
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void importOnStartupIfEmpty() {
        if (properties.importEnabled() && properties.importOnStartupIfEmpty() && importService.isEmpty()) {
            log.info("context=zarcImport, trigger=startup");
            dispatch();
        }
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }

    private void dispatch() {
        executor.execute(() -> {
            try {
                importService.execute(properties.safras());
            } catch (RuntimeException e) {
                // sem isto a exceção morreria na thread do executor sem ninguém ver
                log.error("context=zarcImport, result=failed", e);
            }
        });
    }
}
