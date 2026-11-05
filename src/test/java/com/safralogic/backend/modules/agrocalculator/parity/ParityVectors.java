package com.safralogic.backend.modules.agrocalculator.parity;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

/**
 * Saída dos vetores de paridade da calculadora offline (app mobile).
 *
 * Os testes {@code *VectorsTest} deste pacote gravam, em JSON, a entrada e a
 * resposta COMPLETA que o Java produz. O app Dart carrega esses arquivos e
 * compara o JSON inteiro (nada é ajustado para passar). Pasta de saída:
 * propriedade {@code calculator.vectors.dir}; sem ela, {@code target/calculator-vectors}.
 *
 * Para regerar no repositório do app:
 * <pre>
 * ./mvnw test -Dtest='*VectorsTest' \
 *   -Dcalculator.vectors.dir=../safralogic-mobile/test/fixtures/calculator
 * </pre>
 */
final class ParityVectors {

    static final ObjectMapper MAPPER = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    private ParityVectors() {
    }

    static Path outputDir() throws IOException {
        Path dir = Paths.get(System.getProperty("calculator.vectors.dir", "target/calculator-vectors"));
        Files.createDirectories(dir);
        return dir;
    }

    static void write(String fileName, Object content) throws IOException {
        Files.writeString(outputDir().resolve(fileName), MAPPER.writeValueAsString(content) + "\n",
                StandardCharsets.UTF_8);
    }
}
