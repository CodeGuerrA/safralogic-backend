package com.safralogic.backend.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Fronteiras da plataforma, lidas dos imports de src/main (sem biblioteca nova). Uma dependência nova na
 * direção errada falha aqui, em vez de passar calada.
 */
class PlatformModuleBoundariesTest {

    private static final Path ROOT = Path.of("src/main/java/com/safralogic/backend");

    /** Arquivos de {@code folder} (relativo a ROOT) que têm alguma linha casando com {@code forbidden}. */
    private static List<String> filesImporting(String folder, String forbidden) throws IOException {
        Pattern pattern = Pattern.compile("^import (?:static )?" + forbidden, Pattern.MULTILINE);
        try (Stream<Path> files = Files.walk(ROOT.resolve(folder))) {
            return files.filter(path -> path.toString().endsWith(".java")).filter(path -> {
                try {
                    return pattern.matcher(Files.readString(path)).find();
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            }).map(path -> ROOT.relativize(path).toString()).sorted().toList();
        }
    }

    @Test
    void shared_neverDependsOnAModule() throws IOException {
        // shared é a base de todos os módulos: se ele importa um módulo, a seta fecha um ciclo.
        assertThat(filesImporting("shared", "com\\.safralogic\\.backend\\.modules\\.")).isEmpty();
    }

    @Test
    void sync_neverDependsOnAnotherModule() throws IOException {
        // O sync conhece só a própria porta (SyncItemLoader); cada módulo entrega o seu loader. Se o sync
        // importar repositório ou mapeador alheio, renomear algo lá quebra aqui sem o módulo dono saber.
        assertThat(filesImporting("modules/sync", "com\\.safralogic\\.backend\\.modules\\.(?!sync\\.)")).isEmpty();
    }

    @Test
    void reports_neverDependsOnTheAiModule() throws IOException {
        // A IA escreve a síntese implementando a porta do relatório (ReportSynthesisPort). Se o relatório
        // importar a IA, os dois módulos passam a depender um do outro.
        assertThat(filesImporting("modules/reports", "com\\.safralogic\\.backend\\.modules\\.ai\\.")).isEmpty();
    }

    @Test
    void applicationAndDomainOfReports_neverDependOnTheApiLayer() throws IOException {
        // O corpo da rota (ReportRequestDTO) se converte em GenerateReportDomainRequest na entrada.
        String api = "com\\.safralogic\\.backend\\.modules\\.reports\\.api\\.";
        assertThat(filesImporting("modules/reports/application", api)).isEmpty();
        assertThat(filesImporting("modules/reports/domain", api)).isEmpty();
    }

    @Test
    void reportsModule_importOfCadastroInfrastructure_nenhum() throws IOException {
        // A busca do histórico pergunta os ids às facades de consulta (FieldIdSearch, CycleIdSearch); entidade JPA
        // de outro módulo no relatório traria de volta o join entre módulos.
        String others = "com\\.safralogic\\.backend\\.modules\\.(?:field|cycle|farm|producer|operation|visit)\\.infrastructure\\.";
        assertThat(filesImporting("modules/reports", others)).isEmpty();
    }

    @Test
    void reportsRepositories_queryNamingForeignJpaEntity_nenhuma() throws IOException {
        // O HQL cita a entidade pelo nome, sem import: o teste acima não pega. O texto das consultas pega.
        Pattern foreignEntity = Pattern.compile("\\b(?:Field|Cycle|Farm|Producer|Operation|Visit)JpaEntity\\b");
        List<String> offenders;
        try (Stream<Path> files = Files.walk(ROOT.resolve("modules/reports/infrastructure"))) {
            offenders = files.filter(path -> path.toString().endsWith(".java")).filter(path -> {
                try {
                    return foreignEntity.matcher(Files.readString(path)).find();
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            }).map(path -> ROOT.relativize(path).toString()).sorted().toList();
        }

        assertThat(offenders).isEmpty();
    }
}
