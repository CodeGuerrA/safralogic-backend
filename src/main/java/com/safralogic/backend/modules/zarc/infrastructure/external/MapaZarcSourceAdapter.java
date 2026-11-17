package com.safralogic.backend.modules.zarc.infrastructure.external;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.zarc.domain.model.MunicipalityWindow;
import com.safralogic.backend.modules.zarc.domain.model.PlantingManagement;
import com.safralogic.backend.modules.zarc.domain.model.PlantingWindow;
import com.safralogic.backend.modules.zarc.domain.model.RiskLevel;
import com.safralogic.backend.modules.zarc.domain.model.SourceRelease;
import com.safralogic.backend.modules.zarc.domain.model.SoilGroup;
import com.safralogic.backend.modules.zarc.domain.model.ZarcCrop;
import com.safralogic.backend.modules.zarc.domain.model.ZarcMunicipality;
import com.safralogic.backend.modules.zarc.domain.port.ReadStats;
import com.safralogic.backend.modules.zarc.domain.port.SourceReader;
import com.safralogic.backend.modules.zarc.domain.port.ZarcSourcePort;

import lombok.extern.slf4j.Slf4j;

/**
 * Lê a Tábua de Risco do ZARC dos dados abertos do MAPA (CC-BY).
 *
 * O link de cada safra vem do catálogo CKAN ({@code package_show}), porque o identificador do arquivo muda quando
 * o MAPA republica. As safras mantidas também saem do catálogo, pelo nome ({@link ZarcSafraSelection}).
 *
 * VERSÃO = SHA-256 DO CONTEÚDO, não a data do catálogo. Duas fontes: o CHANGELOG do CKAN (v2.5.1: "Updating a
 * resource via upload now saves the last_modified value in the resource") e o dicionário de dados de 2026 do MAPA
 * ("Periodicidade de Atualização: Diário"). O MAPA republica tudo todo dia, então last_modified (e o ETag, que é
 * mtime-tamanho) muda sempre, mesmo com dado igual; hash e size vêm vazios no CKAN. Só a impressão digital do
 * arquivo baixado diz se o dado mudou: igual à gravada, a safra é pulada sem tocar no banco. O arquivo (~250 MB) é
 * baixado sempre; o que se evita é regravar. O arquivo
 * (~250 MB) é baixado inteiro para um temporário, com prazo total, e só então lido linha a linha (separador ";",
 * UTF-8 com BOM, uma linha por município, cultura, solo e ciclo, com os 36 decêndios): a conexão com a internet
 * nunca fica presa à gravação no banco. Só passam as culturas do {@link ZarcCrop}, em plantio de sequeiro ou
 * irrigado (Cod_Outros_Manejos 1 ou 2, com o nível de manejo Cod_NM quando a linha tem) e sem clima específico (Cod_Clima = 0). Linha malformada dessas culturas é pulada e
 * contada; passou do limite, a safra é abortada.
 *
 * O destino de tudo o que se baixa passa pela {@link ZarcUrlPolicy}: a URL do CSV vem do catálogo, que é dado de fora.
 *
 * O servidor recusa o User-Agent de ferramentas de linha de comando e responde com o padrão do HttpClient do Java:
 * ver {@link ZarcHttpFetcher}.
 *
 * Dicionário de dados: https://dados.agricultura.gov.br/dataset/6d3d141c-885e-41a4-ab7f-dc8ff323b96f/resource/bebb0ebb-bc75-460c-b900-a7a1ebd87bee/download/dicionario-de-dados-tabua-de-risco-2026.pdf
 */
@Slf4j
public class MapaZarcSourceAdapter implements ZarcSourcePort {

    private static final String CLIMATE_NOT_APPLICABLE = "0";
    private static final String NO_MANAGEMENT_LEVEL = "0";

    private final ObjectMapper objectMapper;
    private final ZarcUrlPolicy urlPolicy;
    private final ZarcHttpFetcher fetcher;
    private final String portalUrl;
    private final String datasetId;
    private final int maxLineChars;

    /** Montado pela {@link ZarcHttpConfig}: recebe o buscador pronto e só os dois valores do catálogo que usa. */
    MapaZarcSourceAdapter(ZarcHttpFetcher fetcher, ZarcUrlPolicy urlPolicy, ObjectMapper objectMapper,
            String portalUrl, String datasetId, int maxLineChars) {
        this.fetcher = fetcher;
        this.urlPolicy = urlPolicy;
        this.objectMapper = objectMapper;
        this.portalUrl = portalUrl;
        this.datasetId = datasetId;
        this.maxLineChars = maxLineChars;
    }

    @Override
    public List<String> discoverSafras() {
        List<String> names = new ArrayList<>();
        csvResources().forEach(resource -> names.add(resource.path("name").asText()));
        return ZarcSafraSelection.select(names);
    }

    @Override
    public Optional<SourceRelease> findRelease(String safra) {
        String marker = ZarcSafraSelection.PERENNIAL.equals(safra) ? "Perene" : "Safra " + safra;
        for (JsonNode resource : csvResources()) {
            if (resource.path("name").asText().contains(marker)) {
                return Optional.of(new SourceRelease(safra, urlPolicy.require(resource.path("url").asText()).toString()));
            }
        }
        log.warn("context=zarcSource, action=findResource, result=notPublished, safra={}", safra);
        return Optional.empty();
    }

    private List<JsonNode> csvResources() {
        URI catalog = urlPolicy.require(portalUrl + "/api/3/action/package_show?id=" + datasetId);
        String body = fetcher.getString(catalog);
        JsonNode resources;
        try {
            resources = objectMapper.readTree(body).path("result").path("resources");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        List<JsonNode> csv = new ArrayList<>();
        for (JsonNode resource : resources) {
            if ("CSV".equalsIgnoreCase(resource.path("format").asText())) {
                csv.add(resource);
            }
        }
        return csv;
    }

    @Override
    public SourceReader open(SourceRelease release) {
        URI location = urlPolicy.require(release.location());
        Path file = createTempFile();
        try {
            fetcher.downloadTo(location, file);
            String fingerprint = sha256(file);
            InputStream input = Files.newInputStream(file);
            try {
                return new CsvReader(input, release.safra(), DEFAULT_MAX_DISCARDED, () -> deleteQuietly(file),
                        fingerprint, maxLineChars);
            } catch (IOException | RuntimeException e) {
                closeQuietly(input);
                throw e;
            }
        } catch (IOException e) {
            deleteQuietly(file);
            throw new UncheckedIOException(e);
        } catch (RuntimeException e) {
            deleteQuietly(file);
            throw e;
        }
    }

    /** SHA-256 em hexadecimal, lendo o arquivo do disco em blocos (nunca inteiro na memória). */
    static String sha256(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[1 << 16];
            int read;
            while ((read = in.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }

    private static Path createTempFile() {
        try {
            return Files.createTempFile("zarc-", ".csv");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void closeQuietly(InputStream input) {
        try {
            input.close();
        } catch (IOException e) {
            log.warn("context=zarcSource, action=closeInput, result=failed, error={}", e.getMessage());
        }
    }

    private static void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.warn("context=zarcSource, action=deleteTempFile, result=failed, error={}", e.getMessage());
        }
    }

    /** Descartadas acima disto a safra é abortada; o outro limite é 1% das linhas das culturas do sistema. */
    static final int DEFAULT_MAX_DISCARDED = 1000;
    private static final int LOGGED_BAD_LINES = 5;

    /** Teto padrão de uma linha do CSV (as reais têm algumas dezenas de caracteres). */
    static final int DEFAULT_MAX_LINE_CHARS = 1 << 16;

    /** Leitor linha a linha do CSV; só devolve as linhas que o sistema usa. */
    static final class CsvReader implements SourceReader, Iterator<MunicipalityWindow> {

        private final BufferedReader reader;
        private final CsvColumns columns;
        private final String expectedSafra;
        private final int maxDiscarded;
        private final Runnable onClose;
        private final String fingerprint;
        private final int maxLineChars;
        private final AtomicBoolean closed = new AtomicBoolean(false);
        private final Map<ZarcCrop, Long> accepted = new EnumMap<>(ZarcCrop.class);
        private long linesRead;
        private long discarded;
        private boolean finished;
        private MunicipalityWindow next;

        CsvReader(InputStream input, String expectedSafra) throws IOException {
            this(input, expectedSafra, DEFAULT_MAX_DISCARDED, () -> {
            });
        }

        CsvReader(InputStream input, String expectedSafra, int maxDiscarded, Runnable onClose) throws IOException {
            this(input, expectedSafra, maxDiscarded, onClose, null);
        }

        /** @param onClose roda uma vez ao fechar (apaga o arquivo baixado); @param fingerprint SHA-256 do arquivo */
        CsvReader(InputStream input, String expectedSafra, int maxDiscarded, Runnable onClose, String fingerprint)
                throws IOException {
            this(input, expectedSafra, maxDiscarded, onClose, fingerprint, DEFAULT_MAX_LINE_CHARS);
        }

        /** @param maxLineChars teto de uma linha: a que passar disso chega cortada e conta como ilegível */
        CsvReader(InputStream input, String expectedSafra, int maxDiscarded, Runnable onClose, String fingerprint,
                int maxLineChars) throws IOException {
            this.maxLineChars = maxLineChars;
            this.fingerprint = fingerprint;
            this.expectedSafra = expectedSafra;
            this.maxDiscarded = maxDiscarded;
            this.onClose = onClose;
            this.reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8), 1 << 16);
            String header = readBoundedLine();
            if (header == null) {
                throw new ZarcSourceFormatException("A tábua do ZARC veio vazia");
            }
            this.columns = new CsvColumns(header);
            advance();
        }

        @Override
        public Iterator<MunicipalityWindow> rows() {
            return this;
        }

        @Override
        public String fingerprint() {
            return fingerprint;
        }

        @Override
        public ReadStats stats() {
            return new ReadStats(linesRead, discarded, Map.copyOf(accepted));
        }

        @Override
        public boolean hasNext() {
            return next != null;
        }

        @Override
        public MunicipalityWindow next() {
            if (next == null) {
                throw new NoSuchElementException();
            }
            MunicipalityWindow current = next;
            advance();
            return current;
        }

        /**
         * Como readLine, mas guarda no máximo maxLineChars + 1 caracteres da linha e descarta o resto até a quebra: uma
         * "linha" sem fim não vira uma String gigante. A linha maior que o teto sai com maxLineChars + 1 caracteres,
         * e o parse a recusa.
         */
        private String readBoundedLine() throws IOException {
            StringBuilder line = new StringBuilder();
            int ch = reader.read();
            if (ch == -1) {
                return null;
            }
            while (ch != -1 && ch != '\n' && ch != '\r') {
                if (line.length() <= maxLineChars) {
                    line.append((char) ch);
                }
                ch = reader.read();
            }
            if (ch == '\r') {
                reader.mark(1);
                if (reader.read() != '\n') {
                    reader.reset();
                }
            }
            return line.toString();
        }

        private void advance() {
            try {
                String line;
                while ((line = readBoundedLine()) != null) {
                    if (line.isBlank()) {
                        continue;
                    }
                    linesRead++;
                    Optional<MunicipalityWindow> row = parseOrDiscard(line);
                    if (row.isPresent()) {
                        accepted.merge(row.get().window().crop(), 1L, Long::sum);
                        next = row.get();
                        return;
                    }
                }
                next = null;
                verifyDiscardedRatio();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        /** Linha ruim das culturas do sistema: pula, conta e avisa; só o excesso derruba a safra. */
        private Optional<MunicipalityWindow> parseOrDiscard(String line) {
            try {
                return parse(line);
            } catch (RuntimeException e) {
                discarded++;
                if (discarded <= LOGGED_BAD_LINES) {
                    log.warn("context=zarcSource, action=parseLine, result=discarded, safra={}, line={}, error={}",
                            expectedSafra, linesRead + 1, e.toString());
                }
                if (discarded > maxDiscarded) {
                    throw new ZarcSourceFormatException("A tábua do ZARC " + expectedSafra + " tem mais de "
                            + maxDiscarded + " linhas ilegíveis; a safra foi abortada");
                }
                return Optional.empty();
            }
        }

        /** No fim da leitura: mais de 1% das linhas das culturas do sistema ilegíveis é arquivo estragado. */
        private void verifyDiscardedRatio() {
            if (finished) {
                return;
            }
            finished = true;
            long candidates = discarded + accepted.values().stream().mapToLong(Long::longValue).sum();
            if (discarded > 0 && discarded * 100 > candidates) {
                throw new ZarcSourceFormatException("A tábua do ZARC " + expectedSafra + " tem " + discarded
                        + " linhas ilegíveis em " + candidates + " das culturas do sistema (mais de 1%); a safra foi abortada");
            }
        }

        private Optional<MunicipalityWindow> parse(String line) {
            if (line.length() > maxLineChars) {
                throw new IllegalArgumentException("linha maior que o limite de " + maxLineChars + " caracteres");
            }
            String[] cells = line.split(";", -1);
            if (cells.length < columns.minimumWidth()) {
                throw new IllegalArgumentException("linha com " + cells.length + " células");
            }
            Optional<ZarcCrop> crop = ZarcCrop.fromCode(cells[columns.cropCode].trim());
            if (crop.isEmpty()) {
                return Optional.empty();
            }
            // 3 (irrigado com controle de geada) nenhuma cultura nossa tem: fica de fora por ora
            Optional<PlantingManagement> management = PlantingManagement
                    .fromCode(Integer.parseInt(cells[columns.management].trim()));
            if (management.isEmpty() || !CLIMATE_NOT_APPLICABLE.equals(cells[columns.climate].trim())) {
                return Optional.empty();
            }
            Integer managementLevel = parseManagementLevel(cells);
            Optional<SoilGroup> soil = SoilGroup.fromCode(Integer.parseInt(cells[columns.soil].trim()));
            if (soil.isEmpty()) {
                return Optional.empty();
            }
            List<RiskLevel> risks = new ArrayList<>(36);
            for (int i = 0; i < 36; i++) {
                risks.add(RiskLevel.fromPercent(Integer.parseInt(cells[columns.firstDecendio + i].trim())));
            }
            ZarcMunicipality municipality = new ZarcMunicipality(Long.parseLong(cells[columns.ibge].trim()),
                    cells[columns.municipality].trim(), cells[columns.uf].trim());
            String safra = cells[columns.safraStart].isBlank() ? "PERENE"
                    : cells[columns.safraStart].trim() + "/" + cells[columns.safraEnd].trim();
            if (!safra.equals(expectedSafra) || crop.get().isPerennial() != "PERENE".equals(safra)) {
                return Optional.empty();
            }
            PlantingWindow window = new PlantingWindow(safra, crop.get(), municipality.ibgeCode(), soil.get(),
                    Integer.parseInt(cells[columns.cycle].trim()), cells[columns.ordinance].trim(), risks,
                    management.get(), managementLevel);
            return Optional.of(new MunicipalityWindow(municipality, window));
        }

        /**
         * Cod_NM 1 a 4; vazio, 0 ou coluna ausente no arquivo é linha sem nível. O dicionário de dados 2026 só define
         * 1 a 4, mas a tábua 2026/2027 republicada em 17/11/2026 traz 0 no Milho 2ª Safra inteiro e em parte do Trigo,
         * e nunca numa chave que também tenha 1 a 4: o 0 é o vazio escrito de outro jeito.
         */
        private Integer parseManagementLevel(String[] cells) {
            if (columns.managementLevel < 0) {
                return null;
            }
            String cell = cells[columns.managementLevel].trim();
            if (cell.isEmpty() || NO_MANAGEMENT_LEVEL.equals(cell)) {
                return null;
            }
            return Integer.valueOf(cell);
        }

        @Override
        public void close() {
            if (!closed.compareAndSet(false, true)) {
                return;
            }
            try {
                reader.close();
            } catch (IOException e) {
                log.warn("context=zarcSource, action=close, result=failed, error={}", e.getMessage());
            } finally {
                onClose.run();
            }
        }
    }

    /** Posição de cada coluna, achada pelo nome do cabeçalho: a ordem das colunas não é contrato do MAPA. */
    private static final class CsvColumns {

        final int safraStart;
        final int safraEnd;
        final int cropCode;
        final int cycle;
        final int soil;
        final int ibge;
        final int uf;
        final int municipality;
        final int climate;
        final int management;
        /** -1 quando o arquivo não tem Cod_NM (o de perenes pode não ter). */
        final int managementLevel;
        final int ordinance;
        final int firstDecendio;

        CsvColumns(String header) {
            List<String> names = Arrays.stream(header.replace("﻿", "").split(";", -1)).map(String::trim)
                    .toList();
            safraStart = index(names, "SafraIni");
            safraEnd = index(names, "SafraFin");
            cropCode = index(names, "Cod_Cultura");
            cycle = index(names, "Cod_Ciclo");
            soil = index(names, "Cod_Solo");
            ibge = index(names, "geocodigo");
            uf = index(names, "UF");
            municipality = index(names, "municipio");
            climate = index(names, "Cod_Clima");
            management = index(names, "Cod_Outros_Manejos");
            managementLevel = names.indexOf("Cod_NM");
            ordinance = index(names, "Portaria");
            firstDecendio = index(names, "dec1");
            if (index(names, "dec36") != firstDecendio + 35) {
                throw new ZarcSourceFormatException("Os decêndios dec1 a dec36 não estão em colunas seguidas");
            }
        }

        int minimumWidth() {
            return firstDecendio + 36;
        }

        private static int index(List<String> names, String column) {
            int position = names.indexOf(column);
            if (position < 0) {
                throw new ZarcSourceFormatException("A tábua do ZARC não tem a coluna " + column);
            }
            return position;
        }
    }
}
