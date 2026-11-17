package com.safralogic.backend.modules.zarc.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.zarc.domain.model.MunicipalityWindow;
import com.safralogic.backend.modules.zarc.domain.model.SourceRelease;
import com.safralogic.backend.modules.zarc.domain.model.ZarcCrop;
import com.safralogic.backend.modules.zarc.domain.port.ZarcSourcePort;
import com.safralogic.backend.modules.zarc.domain.port.ReadStats;
import com.safralogic.backend.modules.zarc.domain.port.SourceReader;
import com.safralogic.backend.modules.zarc.domain.port.ZarcWindowImportPort;

@ExtendWith(MockitoExtension.class)
class ImportZarcServiceTest {

    @Mock
    private ZarcSourcePort sourcePort;
    @Mock
    private ZarcWindowImportPort importPort;

    private ImportZarcService service;

    @BeforeEach
    void buildService() {
        service = new ImportZarcService(sourcePort, importPort);
    }

    private static final class FakeReader implements SourceReader {

        final AtomicInteger closes = new AtomicInteger();
        final String fingerprint;

        FakeReader(String fingerprint) {
            this.fingerprint = fingerprint;
        }

        @Override
        public String fingerprint() {
            return fingerprint;
        }

        @Override
        public Iterator<MunicipalityWindow> rows() {
            return List.<MunicipalityWindow>of().iterator();
        }

        @Override
        public ReadStats stats() {
            return new ReadStats(10, 1, Map.of(ZarcCrop.SOYBEAN, 9L));
        }

        @Override
        public void close() {
            closes.incrementAndGet();
        }
    }

    private SourceRelease givenRelease(String safra, FakeReader reader) {
        SourceRelease release = new SourceRelease(safra, "https://dados.agricultura.gov.br/" + safra);
        when(sourcePort.findRelease(safra)).thenReturn(Optional.of(release));
        when(sourcePort.open(release)).thenReturn(reader);
        return release;
    }

    @Test
    @DisplayName("Safra que falha ao gravar não derruba as outras: a falha fica isolada e o leitor é fechado")
    void execute_failedSeason_naoParaAsOutras() {
        FakeReader readerA = new FakeReader("hA");
        FakeReader readerB = new FakeReader("hB");
        givenRelease("2025/2026", readerA);
        givenRelease("2026/2027", readerB);
        when(importPort.loadedVersion(any())).thenReturn(Optional.empty());
        when(importPort.replaceSafra(eq("2025/2026"), any(), any())).thenThrow(new IllegalStateException("boom"));
        when(importPort.replaceSafra(eq("2026/2027"), eq("hB"), any())).thenReturn(5L);

        long total = service.execute(List.of("2025/2026", "2026/2027"));

        assertEquals(5L, total);
        assertEquals(1, readerA.closes.get());
        assertEquals(1, readerB.closes.get());
    }

    @Test
    @DisplayName("Falha ao abrir (rede) numa safra também fica isolada")
    void execute_openFailure_isolaASeason() {
        SourceRelease broken = new SourceRelease("2025/2026", "x");
        when(sourcePort.findRelease("2025/2026")).thenReturn(Optional.of(broken));
        when(sourcePort.open(broken)).thenThrow(new IllegalStateException("sem rede"));
        givenRelease("2026/2027", new FakeReader("h2"));
        when(importPort.loadedVersion(any())).thenReturn(Optional.empty());
        when(importPort.replaceSafra(eq("2026/2027"), eq("h2"), any())).thenReturn(7L);

        assertEquals(7L, service.execute(List.of("2025/2026", "2026/2027")));
    }

    @Test
    @DisplayName("Safra que a fonte não publica é pulada sem erro e sem gravar")
    void execute_unpublishedSeason_pulaSemGravar() {
        when(sourcePort.findRelease("2030/2031")).thenReturn(Optional.empty());

        assertEquals(0L, service.execute(List.of("2030/2031")));
        verify(importPort, never()).replaceSafra(any(), any(), any());
    }

    @Test
    @DisplayName("Mesma impressão digital da gravada: pula a safra sem tocar no banco, e fecha o leitor")
    void execute_sameHash_pulaSemTocarNoDatabase() {
        FakeReader reader = new FakeReader("abc123");
        givenRelease("2026/2027", reader);
        when(importPort.loadedVersion("2026/2027")).thenReturn(Optional.of("abc123"));

        assertEquals(0L, service.execute(List.of("2026/2027")));
        verify(importPort, never()).replaceSafra(any(), any(), any());
        assertEquals(1, reader.closes.get());
    }

    @Test
    @DisplayName("Impressão digital diferente da gravada recarrega a safra gravando o hash novo")
    void execute_differentHash_recarregaASeason() {
        givenRelease("2026/2027", new FakeReader("novo"));
        when(importPort.loadedVersion("2026/2027")).thenReturn(Optional.of("antigo"));
        when(importPort.replaceSafra(eq("2026/2027"), eq("novo"), any())).thenReturn(3L);

        assertEquals(3L, service.execute(List.of("2026/2027")));
    }

    @Test
    @DisplayName("Safra nunca gravada é carregada")
    void execute_neverLoadedSeason_carregaASeason() {
        givenRelease("2026/2027", new FakeReader("h"));
        when(importPort.loadedVersion("2026/2027")).thenReturn(Optional.empty());
        when(importPort.replaceSafra(eq("2026/2027"), eq("h"), any())).thenReturn(9L);

        assertEquals(9L, service.execute(List.of("2026/2027")));
    }

    // ---- descoberta ----

    @Test
    @DisplayName("Lista fixa por propriedade: não consulta a descoberta do catálogo")
    void execute_fixedList_naoConsultaADiscovery() {
        givenRelease("2026/2027", new FakeReader("h"));
        when(importPort.loadedVersion(any())).thenReturn(Optional.empty());
        when(importPort.replaceSafra(any(), any(), any())).thenReturn(1L);

        service.execute(List.of("2026/2027"));

        verify(sourcePort, never()).discoverSafras();
    }

    @Test
    @DisplayName("Lista vazia usa as safras descobertas no catálogo")
    void execute_emptyList_usaAsSeasonsDescobertas() {
        when(sourcePort.discoverSafras()).thenReturn(List.of("2026/2027"));
        givenRelease("2026/2027", new FakeReader("h"));
        when(importPort.loadedVersion(any())).thenReturn(Optional.empty());
        when(importPort.replaceSafra(eq("2026/2027"), eq("h"), any())).thenReturn(4L);

        assertEquals(4L, service.execute(List.of()));
    }

    @Test
    @DisplayName("Catálogo fora do ar ou sem safra reconhecível: nada é baixado, gravado nem apagado")
    void execute_discoveryFails_naoBaixaNemGravaNemApaga() {
        when(sourcePort.discoverSafras()).thenThrow(new IllegalStateException("catálogo fora do ar"));

        assertEquals(0L, service.execute(List.of()));
        verify(sourcePort, never()).findRelease(any());
        verify(importPort, never()).replaceSafra(any(), any(), any());
        verify(importPort, never()).removeOutdatedSafras(any());
    }

    // ---- limpeza ----

    private static final List<String> FULL = List.of("2026/2027", "2025/2026", "PERENE");

    private void givenAllLoaded(List<String> safras) {
        for (String safra : safras) {
            givenRelease(safra, new FakeReader("h-" + safra));
            when(importPort.loadedVersion(safra)).thenReturn(Optional.of("h-" + safra));
        }
    }

    @Test
    @DisplayName("Rodada completa (2 safras de ano e perenes, todas carregadas ou iguais): apaga as que saíram")
    void execute_completeRound_apagaAsSeasonsAntigas() {
        when(sourcePort.discoverSafras()).thenReturn(FULL);
        givenAllLoaded(FULL);

        service.execute(List.of());

        verify(importPort).removeOutdatedSafras(FULL);
    }

    @Test
    @DisplayName("Safra carregada agora (hash novo) também conta como carregada para a limpeza")
    void execute_reloadedSeason_contaComoCarregadaNoCleanup() {
        when(sourcePort.discoverSafras()).thenReturn(FULL);
        givenAllLoaded(FULL);
        when(importPort.loadedVersion("2026/2027")).thenReturn(Optional.of("velho"));
        when(importPort.replaceSafra(eq("2026/2027"), any(), any())).thenReturn(2L);

        service.execute(List.of());

        verify(importPort).removeOutdatedSafras(FULL);
    }

    @Test
    @DisplayName("Se uma safra selecionada falhou, nada é apagado nessa rodada")
    void execute_oneFailure_naoApagaNada() {
        when(sourcePort.discoverSafras()).thenReturn(FULL);
        givenAllLoaded(List.of("2026/2027", "PERENE"));
        SourceRelease broken = new SourceRelease("2025/2026", "x");
        when(sourcePort.findRelease("2025/2026")).thenReturn(Optional.of(broken));
        when(sourcePort.open(broken)).thenThrow(new IllegalStateException("sem rede"));

        service.execute(List.of());

        verify(importPort, never()).removeOutdatedSafras(any());
    }

    @Test
    @DisplayName("Safra selecionada que sumiu do catálogo na hora de baixar conta como falha: sem limpeza")
    void execute_selectedSeasonUnpublished_naoFazCleanup() {
        when(sourcePort.discoverSafras()).thenReturn(FULL);
        givenAllLoaded(List.of("2026/2027", "PERENE"));
        when(sourcePort.findRelease("2025/2026")).thenReturn(Optional.empty());

        service.execute(List.of());

        verify(importPort, never()).removeOutdatedSafras(any());
    }

    @Test
    @DisplayName("Trava (a): seleção sem perenes ou com só 1 safra de ano nunca limpa, mesmo tudo carregado")
    void execute_incompleteSelection_naoFazCleanup() {
        List<String> withoutPerennial = List.of("2026/2027", "2025/2026");
        givenAllLoaded(withoutPerennial);
        service.execute(withoutPerennial);

        List<String> oneYear = List.of("2026/2027", "PERENE");
        when(sourcePort.discoverSafras()).thenReturn(oneYear);
        givenAllLoaded(List.of("PERENE"));
        service.execute(List.of());

        verify(importPort, never()).removeOutdatedSafras(any());
    }

    @Test
    @DisplayName("Trava (a): seleção com 3 safras de ano também não limpa")
    void execute_threeYearlySeasons_naoFazCleanup() {
        List<String> three = List.of("2026/2027", "2025/2026", "2024/2025", "PERENE");
        givenAllLoaded(three);

        service.execute(three);

        verify(importPort, never()).removeOutdatedSafras(any());
    }

    @Test
    @DisplayName("Lista fixa no mesmo formato (2 de ano e perenes) limpa como a automática")
    void execute_fixedListNoFormatoEsperado_fazCleanup() {
        givenAllLoaded(FULL);

        service.execute(FULL);

        verify(importPort).removeOutdatedSafras(FULL);
    }

    @Test
    @DisplayName("Falha na limpeza não vira exceção nem derruba a trava")
    void execute_cleanupFails_apenasRegistraNoLog() {
        when(sourcePort.discoverSafras()).thenReturn(FULL);
        givenAllLoaded(FULL);
        when(importPort.removeOutdatedSafras(any())).thenThrow(new IllegalStateException("banco"));

        assertEquals(0L, service.execute(List.of()));
        assertEquals(0L, service.execute(List.of()));
    }

    @Test
    @DisplayName("Segunda chamada enquanto a primeira roda não faz nada; depois que acaba, volta a rodar")
    void execute_concurrentCall_recusaELiberaOLock() throws Exception {
        FakeReader reader = new FakeReader("v1");
        givenRelease("2026/2027", reader);
        when(importPort.loadedVersion(any())).thenReturn(Optional.empty());
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch proceed = new CountDownLatch(1);
        when(importPort.replaceSafra(eq("2026/2027"), any(), any())).thenAnswer(invocation -> {
            started.countDown();
            assertTrue(proceed.await(10, TimeUnit.SECONDS));
            return 4L;
        });

        CompletableFuture<Long> first = CompletableFuture.supplyAsync(() -> service.execute(List.of("2026/2027")));
        assertTrue(started.await(10, TimeUnit.SECONDS));

        assertEquals(0L, service.execute(List.of("2026/2027")));
        verify(sourcePort, times(1)).findRelease("2026/2027");

        proceed.countDown();
        assertEquals(4L, first.get(10, TimeUnit.SECONDS));

        assertEquals(4L, service.execute(List.of("2026/2027")));
        verify(sourcePort, times(2)).findRelease("2026/2027");
    }

    @Test
    @DisplayName("A trava volta a abrir mesmo quando a importação inteira explode")
    void execute_unexpectedError_liberaOLock() {
        when(sourcePort.findRelease(any())).thenThrow(new IllegalStateException("catálogo fora do ar"));

        service.execute(List.of("2026/2027"));
        service.execute(List.of("2026/2027"));

        verify(sourcePort, times(2)).findRelease("2026/2027");
    }

    @Test
    @DisplayName("isEmpty reflete a tabela")
    void isEmpty_comESemRows_refleteATable() {
        when(importPort.hasData()).thenReturn(false);
        assertTrue(service.isEmpty());
        ZarcWindowImportPort other = mock(ZarcWindowImportPort.class);
        when(other.hasData()).thenReturn(true);
        assertEquals(false, new ImportZarcService(sourcePort, other).isEmpty());
    }
}
