package com.safralogic.backend.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Fronteira dos módulos no SQL escrito à mão (nativo, @Formula, JDBC) e no JPQL. O teste de imports não enxerga
 * esse caso: o SQL cita a tabela pelo nome e o JPQL cita a entidade pelo nome da classe, os dois sem import
 * nenhum, e o search_path do pool acha a tabela em qualquer schema. A regra: o SQL de um módulo só cita tabela do
 * próprio módulo; dado de outro módulo vem pela porta do dono.
 *
 * <p>O dono de cada tabela e de cada entidade sai do {@code @Table}/{@code @Entity} (o módulo onde a classe mora).
 * Lê só a camada {@code infrastructure}, onde mora todo acesso a banco do projeto: os prompts em inglês do
 * assistente ("update fields", "from reports") ficam de fora. O nome da tabela é conferido com a caixa exata e a
 * palavra-chave sem caixa; vale depois de FROM, JOIN, INTO, UPDATE, USING e da vírgula da junção antiga
 * dentro de um FROM.
 *
 * <p>Ponto cego conhecido: SQL montado por concatenação com nome vindo de variável ({@code " FROM " + table}).
 * No projeto o nome da tabela é sempre literal em algum arquivo, e é esse arquivo que o teste pega.
 *
 * <p>A única exceção é o feed de sincronização do app, um modelo de leitura que junta tabelas de vários módulos
 * de propósito (o porquê está no SyncFeedSource). A exceção é por arquivo E por tabela, fechada nos dois
 * sentidos: tabela nova cruzando falha, e exceção que deixou de cruzar também falha.
 */
class NativeSqlModuleBoundariesTest {

    private static final Path MAIN = Path.of("src/main/java/com/safralogic/backend/modules");

    private static final Pattern TABLE = Pattern.compile("@Table\\((?:[^)]*?)\\bname\\s*=\\s*\"([a-z_]+)\"");
    private static final Pattern ENTITY = Pattern.compile("^@Entity\\b", Pattern.MULTILINE);
    private static final Pattern STRING_LITERAL = Pattern.compile("\"\"\"(.*?)\"\"\"|\"((?:[^\"\\\\\\n]|\\\\.)*)\"",
            Pattern.DOTALL);

    /** Arquivo que pode cruzar, as tabelas que ele pode citar, e o porquê no comentário. */
    private static final Map<String, Set<String>> ALLOWED = Map.of(
            // Modelo de leitura do feed do app: a regra de posse num lugar só, provada no PostgreSQL contra a
            // regra em Java (FieldOwnershipRuleMatchesFeedTest).
            "sync/infrastructure/feed/SyncFeedSource.java", Set.of("farms", "fields", "soil_analyses"));

    /** Tabela ou entidade citada fora do módulo dono: em qual arquivo, de qual módulo. */
    private record Crossing(String file, String name, String owner) {
        boolean allowed() {
            return ALLOWED.getOrDefault(file, Set.of()).contains(name);
        }

        @Override
        public String toString() {
            return file + " cita " + name + " (do módulo " + owner + ")";
        }
    }

    private static List<Path> javaFiles() throws IOException {
        try (Stream<Path> files = Files.walk(MAIN)) {
            return files.filter(path -> path.toString().endsWith(".java")).sorted().toList();
        }
    }

    private static String moduleOf(Path file) {
        return MAIN.relativize(file).getName(0).toString();
    }

    private static boolean isInfrastructure(Path file) {
        return MAIN.relativize(file).getName(1).toString().equals("infrastructure");
    }

    private static Map<String, String> tableOwners() throws IOException {
        Map<String, String> owners = new TreeMap<>();
        for (Path file : javaFiles()) {
            Matcher matcher = TABLE.matcher(Files.readString(file));
            while (matcher.find()) {
                owners.put(matcher.group(1), moduleOf(file));
            }
        }
        return owners;
    }

    /** O JPQL cita a entidade pelo nome da classe; o dono é o módulo onde ela mora. */
    private static Map<String, String> entityOwners() throws IOException {
        Map<String, String> owners = new TreeMap<>();
        for (Path file : javaFiles()) {
            if (ENTITY.matcher(Files.readString(file)).find()) {
                owners.put(file.getFileName().toString().replace(".java", ""), moduleOf(file));
            }
        }
        return owners;
    }

    /** Só o texto dentro de aspas: é onde mora o SQL. */
    private static String literalsOf(Path file) throws IOException {
        StringBuilder sql = new StringBuilder();
        Matcher matcher = STRING_LITERAL.matcher(Files.readString(file));
        while (matcher.find()) {
            sql.append(matcher.group(1) != null ? matcher.group(1) : matcher.group(2)).append(' ');
        }
        return sql.toString();
    }

    static Pattern usageOf(String name) {
        // A vírgula só conta dentro de um FROM (a junção antiga, "FROM a x, b y"): solta, ela casaria com frase de
        // prompt ("producers, farms and fields").
        return Pattern.compile("(?:(?i:\\b(?:from|join|into|update|using)\\s+)|(?i:\\bfrom\\b)[^;()]{0,80}?,\\s*)"
                + "(?:[a-z_]+\\.)?"
                + Pattern.quote(name) + "\\b");
    }

    private static List<Crossing> crossings() throws IOException {
        Map<String, String> owners = new TreeMap<>(tableOwners());
        owners.putAll(entityOwners());
        Map<String, Pattern> usage = new TreeMap<>();
        owners.keySet().forEach(name -> usage.put(name, usageOf(name)));

        Stream.Builder<Crossing> out = Stream.builder();
        for (Path file : javaFiles()) {
            if (!isInfrastructure(file)) {
                continue;
            }
            String module = moduleOf(file);
            String sql = literalsOf(file);
            usage.forEach((name, pattern) -> {
                if (!owners.get(name).equals(module) && pattern.matcher(sql).find()) {
                    out.add(new Crossing(MAIN.relativize(file).toString(), name, owners.get(name)));
                }
            });
        }
        return out.build().toList();
    }

    @Test
    void everyTableAndEntity_hasAnOwnerModule() throws IOException {
        // As 23 tabelas que a V5 levou para o schema do módulo, e as 23 entidades delas. Menos que isso: o
        // @Table ou o @Entity mudou de forma e o teste abaixo deixaria de enxergar tabela, passando calado.
        assertThat(tableOwners()).hasSize(23);
        assertThat(entityOwners()).hasSize(23);
    }

    @Test
    void usagePattern_catchesEveryJoinForm_butNotPlainWords() {
        Pattern farms = usageOf("farms");

        assertThat(farms.matcher("SELECT 1 FROM farms f").find()).isTrue();
        assertThat(farms.matcher("select 1 from farm.farms f").find()).isTrue();
        assertThat(farms.matcher("SELECT 1 FROM producers p, farms f").find()).isTrue();
        assertThat(farms.matcher("DELETE FROM fields f USING farms o").find()).isTrue();
        assertThat(farms.matcher("Busque as Farms do produtor").find()).isFalse();
        assertThat(farms.matcher("Propose editing producers, farms and fields").find()).isFalse();
        assertThat(farms.matcher("SELECT 1 FROM farms_archive").find()).isFalse();
    }

    @Test
    void handWrittenSql_citesOnlyTablesOfItsOwnModule() throws IOException {
        List<String> offenders = crossings().stream()
                .filter(crossing -> !crossing.allowed())
                .map(Crossing::toString)
                .toList();

        assertThat(offenders)
                .as("SQL de um módulo lendo tabela de outro: peça o dado pela porta do módulo dono")
                .isEmpty();
    }

    @Test
    void everyAllowedCrossing_stillHappens() throws IOException {
        Set<String> crossing = new TreeSet<>();
        crossings().forEach(c -> crossing.add(c.file() + ":" + c.name()));

        Set<String> allowed = new TreeSet<>();
        ALLOWED.forEach((file, names) -> names.forEach(name -> allowed.add(file + ":" + name)));

        assertThat(crossing).as("exceção que não cruza mais: tire da lista").containsAll(allowed);
    }
}
