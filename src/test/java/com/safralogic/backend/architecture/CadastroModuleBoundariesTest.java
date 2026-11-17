package com.safralogic.backend.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Fronteiras dos módulos de cadastro e campo (producer, farm, field, cycle, operation, visit, zarc), lidas dos
 * imports de src/main (sem biblioteca nova). A regra: um módulo só fala com outro pela facade ou por porta
 * pública do outro. Cada regra abaixo trava o que já está limpo e lista como dívida, em conjunto fechado, o
 * que ainda não está: uma dependência nova falha aqui em vez de passar calada.
 */
class CadastroModuleBoundariesTest {

    private static final Path MAIN = Path.of("src/main/java/com/safralogic/backend/modules");
    private static final Set<String> MODULES = Set.of("producer", "farm", "field", "cycle", "operation", "visit", "zarc");
    private static final Pattern IMPORT = Pattern.compile(
            "^import (?:static )?com\\.safralogic\\.backend\\.modules\\.([a-z]+)\\.([a-z]+)(?:\\.([a-z]+))?", Pattern.MULTILINE);

    /** Import de outro módulo: de qual módulo, para qual módulo, qual camada e subpacote. */
    private record Crossing(String from, String to, String layer, String file) {
    }

    private static List<Crossing> crossings() throws IOException {
        try (Stream<Path> files = Files.walk(MAIN)) {
            return files.filter(path -> path.toString().endsWith(".java")).flatMap(path -> {
                String from = MAIN.relativize(path).getName(0).toString();
                try {
                    Matcher matcher = IMPORT.matcher(Files.readString(path));
                    Stream.Builder<Crossing> out = Stream.builder();
                    while (matcher.find()) {
                        if (!matcher.group(1).equals(from)) {
                            String layer = matcher.group(2) + (matcher.group(3) == null ? "" : "." + matcher.group(3));
                            out.add(new Crossing(from, matcher.group(1), layer, path.getFileName().toString()));
                        }
                    }
                    return out.build();
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            }).toList();
        }
    }

    @Test
    void servicesOfCycleAndVisit_areReachedOnlyThroughTheirFacade() throws IOException {
        // Esses serviços não conferem o dono: quem confere é a facade (CycleAccessGuard/VisitAccessGuard).
        // Importar o serviço de fora pularia a conferência sem nenhum teste falhar.
        List<String> offenders = crossings().stream()
                .filter(c -> (c.to().equals("cycle") || c.to().equals("visit")) && c.layer().equals("application.service"))
                .map(c -> c.from() + " (" + c.file() + ") -> " + c.to() + ".application.service")
                .toList();

        assertThat(offenders).isEmpty();
    }

    @Test
    void domainOfTheCadastroModules_doesNotDependOnApplicationInfrastructureOrAnotherModule() throws IOException {
        List<String> offenders;
        try (Stream<Path> files = Files.walk(MAIN)) {
            offenders = files.filter(path -> path.toString().endsWith(".java"))
                    .filter(path -> MODULES.contains(MAIN.relativize(path).getName(0).toString()))
                    .filter(path -> MAIN.relativize(path).getNameCount() > 2
                            && MAIN.relativize(path).getName(1).toString().equals("domain"))
                    .flatMap(path -> {
                        String own = MAIN.relativize(path).getName(0).toString();
                        try {
                            Matcher matcher = IMPORT.matcher(Files.readString(path));
                            Stream.Builder<String> out = Stream.builder();
                            while (matcher.find()) {
                                String module = matcher.group(1);
                                String layer = matcher.group(2);
                                if (!module.equals(own) || layer.equals("application") || layer.equals("infrastructure")
                                        || layer.equals("api")) {
                                    out.add(path.getFileName() + " importa " + matcher.group());
                                }
                            }
                            return out.build();
                        } catch (IOException e) {
                            throw new IllegalStateException(e);
                        }
                    }).toList();
        }

        assertThat(offenders).isEmpty();
    }

    @Test
    void infrastructureOfAnotherModule_isOnlyUsedWhereItIsAlreadyKnownDebt() throws IOException {
        // Dívida conhecida: relações JPA entre módulos (FarmJpaEntity -> ProducerJpaEntity etc.) e a consulta da
        // visita sobre FieldJpaEntity. Trocar por ids é redesenho grande; aqui só se impede crescer.
        Set<String> knownDebt = Set.of(
                "cycle->field", "farm->field", "farm->producer", "field->farm", "field->operation",
                "operation->field", "producer->farm", "visit->agrilibrary", "visit->field");

        Set<String> found = new TreeSet<>();
        for (Crossing c : crossings()) {
            if (MODULES.contains(c.from()) && c.layer().startsWith("infrastructure")) {
                found.add(c.from() + "->" + c.to());
            }
        }

        assertThat(found).isSubsetOf(knownDebt);
    }

    @Test
    void cadastroModules_onlyUseTheOtherModulesThroughFacadePortEntityEnumEventOrException() throws IOException {
        // Camadas públicas de um módulo para os outros. api (controller/DTO) e infrastructure ficam de fora.
        Set<String> allowedLayers = Set.of("application.facade", "application.event", "application.exception",
                "domain.port", "domain.entity", "domain.enums", "domain.service", "domain.dto", "domain.util",
                "domain.exception");

        List<String> offenders = crossings().stream()
                .filter(c -> MODULES.contains(c.from()))
                .filter(c -> !c.layer().startsWith("infrastructure"))
                .filter(c -> !allowedLayers.contains(c.layer()))
                .map(c -> c.from() + " (" + c.file() + ") -> " + c.to() + "." + c.layer())
                .toList();

        assertThat(offenders).isEmpty();
    }
}
