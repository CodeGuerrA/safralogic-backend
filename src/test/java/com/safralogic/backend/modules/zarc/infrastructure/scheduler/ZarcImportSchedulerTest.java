package com.safralogic.backend.modules.zarc.infrastructure.scheduler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.zarc.application.service.ImportZarcService;

class ZarcImportSchedulerTest {

    private static final List<String> SAFRAS = List.of("2026/2027");

    private final ImportZarcService importService = mock(ImportZarcService.class);
    private ZarcImportScheduler scheduler;

    private ZarcImportScheduler schedulerWith(boolean enabled, boolean onStartup) {
        ZarcImportProperties properties = new ZarcImportProperties(SAFRAS, enabled, onStartup);
        scheduler = new ZarcImportScheduler(importService, properties);
        return scheduler;
    }

    @AfterEach
    void shutdown() {
        if (scheduler != null) {
            scheduler.shutdown();
        }
    }

    @Test
    @DisplayName("O agendador do Spring só dispara: a carga roda no executor do ZARC e a chamada volta na hora")
    void importWeekly_enabled_rodaNoExecutorEVoltaNaHora() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicReference<String> runner = new AtomicReference<>();
        when(importService.execute(SAFRAS)).thenAnswer(invocation -> {
            runner.set(Thread.currentThread().getName());
            started.countDown();
            release.await(10, TimeUnit.SECONDS);
            return 0L;
        });
        ZarcImportScheduler subject = schedulerWith(true, false);

        long begin = System.nanoTime();
        subject.importWeekly();
        long tookMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - begin);

        assertTrue(started.await(10, TimeUnit.SECONDS));
        assertTrue(tookMs < 1000, "a chamada do @Scheduled não pode esperar a carga: " + tookMs + " ms");
        assertTrue(runner.get().startsWith("zarc-import"), runner.get());
        assertNotEquals(Thread.currentThread().getName(), runner.get());
        release.countDown();
    }

    @Test
    @DisplayName("Com a importação desligada, nada é disparado")
    void importWeekly_disabled_naoFazNada() throws Exception {
        schedulerWith(false, true).importWeekly();
        scheduler.importOnStartupIfEmpty();

        Thread.sleep(200);
        verify(importService, never()).execute(SAFRAS);
    }

    @Test
    @DisplayName("Ao subir com a tabela vazia, a carga sai pelo mesmo executor")
    void importOnStartupIfEmpty_emptyTable_rodaNoMesmoExecutor() {
        when(importService.isEmpty()).thenReturn(true);
        AtomicReference<String> runner = new AtomicReference<>();
        when(importService.execute(SAFRAS)).thenAnswer(invocation -> {
            runner.set(Thread.currentThread().getName());
            return 0L;
        });

        schedulerWith(true, true).importOnStartupIfEmpty();

        verify(importService, timeout(5000)).execute(SAFRAS);
        assertTrue(runner.get().startsWith("zarc-import"), runner.get());
    }

    @Test
    @DisplayName("Tabela já carregada: a carga ao subir não dispara")
    void importOnStartupIfEmpty_tableComDados_naoDispara() throws Exception {
        when(importService.isEmpty()).thenReturn(false);

        schedulerWith(true, true).importOnStartupIfEmpty();

        Thread.sleep(200);
        verify(importService, never()).execute(SAFRAS);
    }

    @Test
    @DisplayName("Disparos em sequência não se atropelam: o executor tem uma thread só")
    void importWeekly_variosTriggers_rodaUmDeCadaVez() throws Exception {
        CountDownLatch firstStarted = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicReference<Integer> concurrent = new AtomicReference<>(0);
        AtomicReference<Integer> peak = new AtomicReference<>(0);
        when(importService.execute(SAFRAS)).thenAnswer(invocation -> {
            int now = concurrent.updateAndGet(value -> value + 1);
            peak.updateAndGet(value -> Math.max(value, now));
            firstStarted.countDown();
            release.await(10, TimeUnit.SECONDS);
            concurrent.updateAndGet(value -> value - 1);
            return 0L;
        });
        ZarcImportScheduler subject = schedulerWith(true, false);

        subject.importWeekly();
        assertTrue(firstStarted.await(10, TimeUnit.SECONDS));
        subject.importWeekly();
        release.countDown();

        verify(importService, timeout(5000).times(2)).execute(SAFRAS);
        assertEquals(1, peak.get());
    }
}
