package com.safralogic.backend.modules.zarc.application.service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicBoolean;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.zarc.domain.model.SourceRelease;
import com.safralogic.backend.modules.zarc.domain.port.ZarcSourcePort;
import com.safralogic.backend.modules.zarc.domain.port.ReadStats;
import com.safralogic.backend.modules.zarc.domain.port.SourceReader;
import com.safralogic.backend.modules.zarc.domain.port.ZarcWindowImportPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Mantém a Tábua de Risco do ZARC (dados abertos do MAPA) na tabela local, uma safra por vez. Sem lista configurada,
 * as safras saem do catálogo (as 2 mais novas e a de perenes). Cada safra baixa o arquivo, compara a impressão digital
 * (SHA-256) com a gravada e só troca a anterior, numa transação só, se o conteúdo mudou. No fim de uma rodada em que
 * tudo ficou carregado, as safras antigas que saíram da seleção são apagadas (com as travas de {@link #shouldClean}).
 * Uma importação por vez: a segunda chamada enquanto a primeira roda não faz nada, e a trava sempre volta ao fim.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImportZarcService {

    /** A seleção automática tem sempre estas duas safras de ano; só então a limpeza é segura. */
    private static final int YEARLY_SAFRAS = 2;
    private static final String PERENNIAL = "PERENE";

    private final ZarcSourcePort sourcePort;
    private final ZarcWindowImportPort importPort;

    private final AtomicBoolean running = new AtomicBoolean(false);

    /**
     * Importa as safras configuradas ou, com a lista vazia, as descobertas no catálogo. Safra que falha não derruba
     * as outras; devolve quantas janelas entraram no total. Catálogo fora do ar ou sem safra reconhecível: registra o
     * erro e não mexe no banco.
     */
    public long execute(List<String> configuredSafras) {
        if (!running.compareAndSet(false, true)) {
            log.info("context=zarcImport, result=skipped, reason=alreadyRunning");
            return 0;
        }
        try {
            List<String> safras = configuredSafras.isEmpty() ? discover() : configuredSafras;
            if (safras.isEmpty()) {
                return 0;
            }
            long total = 0;
            boolean allLoaded = true;
            for (String safra : safras) {
                SafraResult result = importSafra(safra);
                total += result.written();
                allLoaded &= result.loaded();
            }
            if (allLoaded && shouldClean(safras)) {
                clean(safras);
            }
            return total;
        } finally {
            running.set(false);
        }
    }

    public boolean isEmpty() {
        return !importPort.hasData();
    }

    private List<String> discover() {
        try {
            List<String> safras = sourcePort.discoverSafras();
            log.info("context=zarcImport, action=discover, safras={}", safras);
            return safras;
        } catch (RuntimeException e) {
            log.error("context=zarcImport, action=discover, result=failed", e);
            return List.of();
        }
    }

    /**
     * Trava (a): só limpa com a seleção inteira e esperada, as 2 safras de ano e a de perenes. Lista fixa de outro
     * formato (ou catálogo que achou menos) nunca apaga nada. A trava (b), de nunca apagar safra mais nova que a
     * seleção, fica no adaptador do banco, junto do SQL.
     */
    private static boolean shouldClean(List<String> safras) {
        long yearly = safras.stream().filter(safra -> !PERENNIAL.equals(safra)).count();
        return yearly == YEARLY_SAFRAS && safras.contains(PERENNIAL);
    }

    private void clean(List<String> selection) {
        try {
            long removed = importPort.removeOutdatedSafras(selection);
            log.info("context=zarcImport, action=cleanOutdated, keep={}, removedWindows={}", selection, removed);
        } catch (RuntimeException e) {
            log.error("context=zarcImport, action=cleanOutdated, result=failed", e);
        }
    }

    /** {@code loaded}: a safra está no banco com o conteúdo atual da fonte (carregada agora ou igual à gravada). */
    private record SafraResult(long written, boolean loaded) {
    }

    private SafraResult importSafra(String safra) {
        long started = System.currentTimeMillis();
        try {
            Optional<SourceRelease> release = sourcePort.findRelease(safra);
            if (release.isEmpty()) {
                return new SafraResult(0, false);
            }
            try (SourceReader reader = sourcePort.open(release.get())) {
                return load(safra, reader, started);
            }
        } catch (RuntimeException e) {
            // com o stack: a causa (rede, formato, banco) está nele, e toString() a esconderia
            log.error("context=zarcImport, safra=" + safra + ", result=failed", e);
            return new SafraResult(0, false);
        }
    }

    private SafraResult load(String safra, SourceReader reader, long started) {
        String fingerprint = reader.fingerprint();
        if (importPort.loadedVersion(safra).filter(loaded -> loaded.equals(fingerprint)).isPresent()) {
            log.info("context=zarcImport, safra={}, result=skipped, reason=sameContent, sha256={}", safra,
                    fingerprint);
            return new SafraResult(0, true);
        }
        long written = importPort.replaceSafra(safra, fingerprint, reader.rows());
        ReadStats stats = reader.stats();
        log.info("context=zarcImport, safra={}, linesRead={}, accepted={}, written={}, discarded={}, "
                + "acceptedByCrop={}, sha256={}, tookMs={}", safra, stats.linesRead(), stats.accepted(), written,
                stats.discarded(), byCropName(stats), fingerprint, System.currentTimeMillis() - started);
        return new SafraResult(written, true);
    }

    private static Map<String, Long> byCropName(ReadStats stats) {
        Map<String, Long> byName = new TreeMap<>();
        stats.acceptedByCrop().forEach((crop, count) -> byName.put(crop.zarcName(), count));
        return byName;
    }
}
