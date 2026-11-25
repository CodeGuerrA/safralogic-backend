package com.safralogic.backend.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;

/**
 * Cada módulo registra o loader do que sincroniza, e o SyncChangesService recusa subir se faltar algum. Sem
 * este teste, a entidade nova sem loader (ou com dois) só apareceria na hora de subir a aplicação.
 */
class EverySyncEntityHasOneLoaderTest {

    private static final Path MODULES = Path.of("src/main/java/com/safralogic/backend/modules");
    private static final Pattern LOADER = Pattern.compile("(?:new SyncLoader<>|SyncLoader\\.batched)\\(SyncEntity\\.(\\w+)");

    @Test
    void everySyncEntity_hasExactlyOneLoaderDeclared() throws IOException {
        Map<SyncEntity, Integer> declared = new EnumMap<>(SyncEntity.class);
        for (SyncEntity entity : SyncEntity.values()) {
            declared.put(entity, 0);
        }
        try (Stream<Path> files = Files.walk(MODULES)) {
            for (Path file : files.filter(path -> path.toString().endsWith("SyncConfig.java")).toList()) {
                Matcher matcher = LOADER.matcher(Files.readString(file));
                while (matcher.find()) {
                    declared.merge(SyncEntity.valueOf(matcher.group(1)), 1, Integer::sum);
                }
            }
        }

        assertThat(declared).allSatisfy((entity, count) -> assertThat(count).as("loaders de " + entity).isEqualTo(1));
    }
}
