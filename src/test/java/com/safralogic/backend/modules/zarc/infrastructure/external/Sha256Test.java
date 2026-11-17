package com.safralogic.backend.modules.zarc.infrastructure.external;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class Sha256Test {

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("SHA-256 do arquivo em hexadecimal (vetor conhecido: 'abc')")
    void sha256_knownVector_retornaHashEsperado() throws IOException {
        Path file = tempDir.resolve("abc.txt");
        Files.write(file, "abc".getBytes(StandardCharsets.UTF_8));

        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                MapaZarcSourceAdapter.sha256(file));
    }

    @Test
    @DisplayName("Arquivo maior que o bloco de leitura dá o mesmo hash que o conteúdo inteiro")
    void sha256_fileMaiorQueOBuffer_retornaMesmoHashDoConteudo() throws IOException {
        byte[] content = new byte[300_000];
        for (int i = 0; i < content.length; i++) {
            content[i] = (byte) (i % 251);
        }
        Path file = tempDir.resolve("big.bin");
        Files.write(file, content);

        String expected;
        try {
            expected = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(content));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
        assertEquals(expected, MapaZarcSourceAdapter.sha256(file));
    }
}
