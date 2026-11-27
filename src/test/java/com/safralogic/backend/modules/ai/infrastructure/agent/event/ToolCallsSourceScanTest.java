package com.safralogic.backend.modules.ai.infrastructure.agent.event;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * O nome em português de cada ferramenta vive só no {@code AssistantTool}. Se alguém voltar a passar o
 * nome técnico como texto para {@code ToolCalls.track}, o cartão do chat perde o nome em português.
 */
class ToolCallsSourceScanTest {

    private static final Path MAIN = Path.of("src/main/java");
    private static final Pattern STRING_AS_TOOL =
            Pattern.compile("ToolCalls\\s*\\.\\s*track(?:Void)?\\s*\\([^,;]+,[^,;]+,\\s*\"");

    @Test
    void noToolCallsTrackReceivesAString() throws IOException {
        List<String> offenders = new ArrayList<>();
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = STRING_AS_TOOL.matcher(Files.readString(file));
                while (m.find()) {
                    offenders.add(file + " @" + m.start());
                }
            }
        }

        assertThat(offenders).as("ToolCalls.track com texto no lugar do AssistantTool").isEmpty();
    }
}
