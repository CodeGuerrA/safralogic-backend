package com.safralogic.backend.modules.agrocalculator.parity;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.zip.GZIPOutputStream;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Saída dos vetores de paridade da calculadora offline (app mobile).
 *
 * Os testes {@code *VectorsTest} deste pacote gravam, em JSON, a entrada e a
 * resposta COMPLETA que o Java produz. O app Dart carrega esses arquivos e
 * compara o JSON inteiro (nada é ajustado para passar). Os arquivos saem comprimidos
 * ({@code .json.gz}). Pasta de saída:
 * propriedade {@code calculator.vectors.dir}; sem ela, {@code target/calculator-vectors}.
 *
 * Para regerar no repositório do app:
 * <pre>
 * ./mvnw test -Dtest='*VectorsTest' \
 *   -Dcalculator.vectors.dir=../safralogic-mobile/test/fixtures/calculator
 * </pre>
 */
final class ParityVectors {

    /** Chaves em ordem alfabética: {@code Map.of} embaralha a ordem a cada execução da JVM, e a saída tem de ser estável. */
    static final ObjectMapper MAPPER = JsonMapper.builder().enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS).build();

    private ParityVectors() {
    }

    static Path outputDir() throws IOException {
        Path dir = Paths.get(System.getProperty("calculator.vectors.dir", "target/calculator-vectors"));
        Files.createDirectories(dir);
        return dir;
    }

    /**
     * Grava {@code <fileName>.gz}: JSON compacto, comprimido. O GZIPOutputStream do Java escreve o
     * cabeçalho sem data, então a mesma entrada gera os mesmos bytes (o diff mostra só o que mudou).
     */
    static void write(String fileName, Object content) throws IOException {
        try (OutputStream file = Files.newOutputStream(outputDir().resolve(fileName + ".gz"));
                GZIPOutputStream gzip = new GZIPOutputStream(file)) {
            gzip.write((MAPPER.writeValueAsString(content) + "\n").getBytes(StandardCharsets.UTF_8));
        }
    }
}
