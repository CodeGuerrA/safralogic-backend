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
}
