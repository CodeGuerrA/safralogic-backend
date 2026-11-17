package com.safralogic.backend.modules.zarc.infrastructure.persistence;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.safralogic.backend.modules.zarc.domain.model.MunicipalityWindow;
import com.safralogic.backend.modules.zarc.domain.model.PlantingManagement;
import com.safralogic.backend.modules.zarc.domain.model.PlantingWindow;
import com.safralogic.backend.modules.zarc.domain.model.RiskLevel;
import com.safralogic.backend.modules.zarc.domain.model.SoilGroup;
import com.safralogic.backend.modules.zarc.domain.model.ZarcCrop;
import com.safralogic.backend.modules.zarc.domain.model.ZarcMunicipality;
import com.safralogic.backend.modules.zarc.domain.port.ZarcWindowImportPort;
import com.safralogic.backend.modules.zarc.domain.port.ZarcWindowQueryPort;

import lombok.RequiredArgsConstructor;

/**
 * Tabela 'zarc_planting_windows' por JDBC: a carga são centenas de milhares de linhas, que o JPA gravaria uma
 * a uma. Insere em lote e, numa transação só por safra, apaga a safra antiga antes (se a carga falha no meio, a
 * safra antiga continua).
 */
@Component
@RequiredArgsConstructor
public class JdbcZarcWindowAdapter implements ZarcWindowQueryPort, ZarcWindowImportPort {

    private static final String INSERT = """
            INSERT INTO zarc_planting_windows
              (safra, crop_code, ibge_code, uf, municipality_name, municipality_key, soil_code, cycle_code,
               ordinance, risks, management_code, management_level)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT ON CONSTRAINT uk_zarc_windows_key DO NOTHING
            """;

    /**
     * A safra vigente de cada cultura: a mais recente carregada para ela em QUALQUER município. Município que não está
     * nela saiu do zoneamento e fica sem janela; pegar o max(safra) do próprio município mostraria como atual uma
     * janela antiga. "PERENE" é a única do café e nunca concorre com safra de ano. O índice (crop_code, safra) serve
     * ao max().
     */
    private static final String SELECT_LATEST = """
            SELECT w.safra, w.crop_code, w.ibge_code, w.soil_code, w.cycle_code, w.ordinance, w.risks,
                   w.management_code, w.management_level
              FROM zarc_planting_windows w
             WHERE w.ibge_code = ?
               AND w.crop_code IN (%s)
               AND w.safra = (SELECT max(l.safra) FROM zarc_planting_windows l WHERE l.crop_code = w.crop_code)
             ORDER BY w.crop_code, w.management_code, w.soil_code, w.cycle_code, w.management_level
            """;

    /** Um município por código do IBGE; o nome vem da linha mais recente (maior id), que é a da carga mais nova. */
    private static final String SELECT_MUNICIPALITY = """
            SELECT DISTINCT ON (ibge_code) ibge_code, municipality_name, uf
              FROM zarc_planting_windows
             WHERE uf = ? AND municipality_key = ?
             ORDER BY ibge_code, id DESC
            """;

    /** Só vale a impressão digital anotada se a safra ainda tem linhas (tabela esvaziada à mão obriga a recarregar). */
    private static final String SELECT_LOADED_VERSION = """
            SELECT v.source_version
              FROM zarc_source_versions v
             WHERE v.safra = ?
               AND EXISTS (SELECT 1 FROM zarc_planting_windows w WHERE w.safra = v.safra)
            """;

    private static final String UPSERT_VERSION = """
            INSERT INTO zarc_source_versions (safra, source_version, loaded_at)
            VALUES (?, ?, now())
            ON CONFLICT (safra) DO UPDATE SET source_version = EXCLUDED.source_version, loaded_at = now()
            """;

    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;
    private final ZarcWindowStoreProperties properties;

    @Override
    public boolean hasData() {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM zarc_planting_windows)", Boolean.class));
    }

    @Override
    public Optional<ZarcMunicipality> findMunicipality(String normalizedName, String uf) {
        List<ZarcMunicipality> found = jdbcTemplate.query(SELECT_MUNICIPALITY, (rs, row) -> new ZarcMunicipality(rs.getLong("ibge_code"), rs.getString("municipality_name"),
                rs.getString("uf")), uf, normalizedName);
        return found.size() == 1 ? Optional.of(found.get(0)) : Optional.empty();
    }

    @Override
    public List<PlantingWindow> findLatestWindows(long ibgeCode, Collection<ZarcCrop> crops) {
        if (crops.isEmpty()) {
            return List.of();
        }
        String placeholders = String.join(",", crops.stream().map(crop -> "?").toList());
        List<Object> args = new ArrayList<>();
        args.add(ibgeCode);
        crops.forEach(crop -> args.add(crop.code()));
        return jdbcTemplate.query(SELECT_LATEST.formatted(placeholders), (rs, row) -> new PlantingWindow(
                rs.getString("safra"), ZarcCrop.fromCode(rs.getString("crop_code")).orElseThrow(), rs.getLong("ibge_code"),
                SoilGroup.fromCode(rs.getInt("soil_code")).orElseThrow(), rs.getInt("cycle_code"),
                rs.getString("ordinance"), parseRisks(rs.getString("risks")),
                PlantingManagement.fromCode(rs.getInt("management_code")).orElseThrow(),
                rs.getInt("management_level") == 0 ? null : rs.getInt("management_level")), args.toArray());
    }

    @Override
    public Optional<String> loadedVersion(String safra) {
        return jdbcTemplate.query(SELECT_LOADED_VERSION, (rs, row) -> rs.getString("source_version"), safra)
                .stream().findFirst();
    }

    /** Safra de ano no formato da tábua; "PERENE" nunca casa e por isso nunca é apagada pela limpeza. */
    private static final Pattern YEARLY_SAFRA = Pattern.compile("\\d{4}/\\d{4}");

    /**
     * Apaga as safras de ano fora de {@code keep} e mais antigas que a mais nova dela (a comparação de texto
     * "AAAA/AAAA" segue a ordem dos anos). Uma transação só para as janelas e as impressões digitais.
     */
    @Override
    public long removeOutdatedSafras(Collection<String> keep) {
        String newest = keep.stream().filter(safra -> YEARLY_SAFRA.matcher(safra).matches()).max(String::compareTo)
                .orElseThrow(() -> new IllegalArgumentException("A seleção não tem nenhuma safra de ano"));
        String placeholders = String.join(",", keep.stream().map(safra -> "?").toList());
        List<Object> args = new ArrayList<>(keep);
        args.add(newest);
        Long removed = transactionTemplate.execute(status -> {
            String condition = "safra ~ '^[0-9]{4}/[0-9]{4}$' AND safra NOT IN (" + placeholders + ") AND safra < ?";
            int windows = jdbcTemplate.update("DELETE FROM zarc_planting_windows WHERE " + condition, args.toArray());
            jdbcTemplate.update("DELETE FROM zarc_source_versions WHERE " + condition, args.toArray());
            return (long) windows;
        });
        return removed == null ? 0 : removed;
    }

    /** A transação só lê o arquivo local já baixado e grava: a internet não fica presa à conexão do banco. */
    @Override
    public long replaceSafra(String safra, String version, Iterator<MunicipalityWindow> windows) {
        Long written = transactionTemplate.execute(status -> {
            jdbcTemplate.update("DELETE FROM zarc_planting_windows WHERE safra = ?", safra);
            storeVersion(safra, version);
            long total = 0;
            List<MunicipalityWindow> batch = new ArrayList<>(properties.batchSize());
            while (windows.hasNext()) {
                batch.add(windows.next());
                if (batch.size() == properties.batchSize()) {
                    total += insert(batch);
                    batch.clear();
                }
            }
            return total + insert(batch);
        });
        return written == null ? 0 : written;
    }

    private void storeVersion(String safra, String version) {
        if (version == null) {
            jdbcTemplate.update("DELETE FROM zarc_source_versions WHERE safra = ?", safra);
            return;
        }
        jdbcTemplate.update(UPSERT_VERSION, safra, version);
    }

    /** Quantas linhas entraram: a chave repetida na tábua é ignorada, não conta. */
    private long insert(List<MunicipalityWindow> batch) {
        if (batch.isEmpty()) {
            return 0;
        }
        long written = 0;
        for (int[] chunk : jdbcTemplate.batchUpdate(INSERT, batch, batch.size(), JdbcZarcWindowAdapter::bind)) {
            for (int count : chunk) {
                written += count == Statement.SUCCESS_NO_INFO ? 1 : count;
            }
        }
        return written;
    }

    private static void bind(PreparedStatement ps, MunicipalityWindow row) throws SQLException {
        PlantingWindow window = row.window();
        ps.setString(1, window.safra());
        ps.setString(2, window.crop().code());
        ps.setLong(3, window.ibgeCode());
        ps.setString(4, row.municipality().uf());
        ps.setString(5, row.municipality().name());
        ps.setString(6, ZarcCrop.normalize(row.municipality().name()));
        ps.setShort(7, (short) window.soilGroup().code());
        ps.setShort(8, (short) window.cycleCode());
        ps.setString(9, window.ordinance());
        ps.setString(10, storeRisks(window.risks()));
        ps.setShort(11, (short) window.management().code());
        ps.setShort(12, (short) (window.managementLevel() == null ? 0 : window.managementLevel()));
    }

    static String storeRisks(List<RiskLevel> risks) {
        StringBuilder digits = new StringBuilder(risks.size());
        risks.forEach(risk -> digits.append(risk.storageDigit()));
        return digits.toString();
    }

    static List<RiskLevel> parseRisks(String digits) {
        List<RiskLevel> risks = new ArrayList<>(digits.length());
        for (char digit : digits.toCharArray()) {
            risks.add(RiskLevel.fromStorageDigit(digit));
        }
        return risks;
    }
}
