package com.safralogic.backend.modules.storage.domain.util;

/**
 * Define as pastas (prefixos) disponíveis para organizar arquivos no MinIO.
 *
 * Cada entrada representa uma "pasta virtual" dentro do bucket.
 * Use sempre um valor deste enum ao gerar um objectKey via {@link ObjectKeyUtils},
 * nunca escreva o prefixo como String solta no código.
 *
 * Exemplo de objectKey gerado: "fotos/21-03-2026-1.jpg"
 *
 * As constantes são identificadores em inglês; o TEXTO do prefixo ("fotos", "relatorios"...) é dado
 * persistido nas chaves já gravadas e não muda.
 */
public enum StorageFolder {

    /** Relatórios gerados ou enviados. */
    REPORTS("relatorios"),

    /** Fotos de visitas técnicas (upload direto do cliente). */
    PHOTOS("fotos"),

    /** PDFs de análise de solo. */
    SOIL_ANALYSES("analises-solo");

    private final String prefix;

    StorageFolder(String prefix) {
        this.prefix = prefix;
    }

    /** Retorna o prefixo com hífen no final, ex: "fotos-". */
    public String prefix() {
        return prefix + "-";
    }
}
