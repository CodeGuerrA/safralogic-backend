package com.safralogic.backend.modules.storage.domain.util;

/**
 * Define as pastas (prefixos) disponíveis para organizar arquivos no MinIO.
 *
 * Cada entrada representa uma "pasta virtual" dentro do bucket.
 * Use sempre um valor deste enum ao gerar um objectKey via {@link ObjectKeyUtils},
 * nunca escreva o prefixo como String solta no código.
 *
 * Exemplo de objectKey gerado: "fotos/21-03-2026-1.jpg"
 */
public enum StorageFolder {

    /** Fotos tiradas durante visitas técnicas. */
    VISITAS("visitas"),

    /** Relatórios gerados ou enviados. */
    RELATORIOS("relatorios"),

    /** Laudos técnicos. */
    LAUDOS("laudos"),

    /** Fotos avulsas (upload direto do cliente). */
    FOTOS("fotos"),

    /** Documentos gerais (contratos, anexos, etc.). */
    DOCUMENTOS("documentos"),

    /** PDFs de análise de solo. */
    ANALISES_SOLO("analises-solo");

    private final String prefix;

    StorageFolder(String prefix) {
        this.prefix = prefix;
    }

    /** Retorna o prefixo com hífen no final, ex: "fotos-". */
    public String prefix() {
        return prefix + "-";
    }
}
