package com.safralogic.backend.modules.storage.domain.util;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDate;

import java.time.format.DateTimeFormatter;

/**
 * Utilitário para geração e extração de objectKeys do MinIO.
 *
 * ObjectKey é o caminho do arquivo dentro do bucket, ex: "fotos/21-03-2026-1.jpg".
 * Sempre use este utilitário para gerar keys — nunca monte Strings manualmente no código.
 */
public final class ObjectKeyUtils {

    /** Formato para documentos e PDFs: 2026-03-21 */
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /** Formato para fotos: 21-03-2026 */
    private static final DateTimeFormatter PHOTO_DATE_FORMATTER = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private ObjectKeyUtils() {}

    /**
     * Gera um objectKey para documentos e PDFs.
     *
     * Exemplo: generate(StorageFolder.RELATORIOS, "laudo-visita.pdf")
     * Resultado: "relatorios/2026-03-21-laudo-visita.pdf"
     *
     * @param folder   pasta de destino no bucket
     * @param filename nome do arquivo com extensão
     */
    public static String generate(StorageFolder folder, String filename) {
        String date = nowDate().format(DATE_FORMATTER);
        return folder.prefix() + date + "-" + filename;
    }

    /**
     * Gera um objectKey para fotos com índice para evitar sobrescrita.
     * A extensão é extraída automaticamente do nome original do arquivo.
     *
     * Exemplo: generatePhoto(StorageFolder.FOTOS, "foto.jpg", 1)
     * Resultado: "fotos/21-03-2026-1.jpg"
     *
     * @param folder           pasta de destino no bucket
     * @param originalFilename nome original do arquivo enviado pelo cliente
     * @param index            índice da foto (evita sobrescrever fotos do mesmo dia)
     */
    public static String generatePhoto(StorageFolder folder, String originalFilename, int index) {
        String date = nowDate().format(PHOTO_DATE_FORMATTER);
        String extension = extractExtension(originalFilename);
        return folder.prefix() + date + "-" + index + "." + extension;
    }

    /**
     * Extrai o objectKey de uma URL completa do MinIO.
     * Se o valor já for um objectKey puro, retorna como está.
     *
     * Exemplo: "http://minio:9000/bucket/fotos/21-03-2026-1.jpg" → "fotos/21-03-2026-1.jpg"
     *
     * @param value URL completa ou objectKey puro
     */
    public static String extractObjectKey(String value) {
        if (value == null || value.isBlank()) return value;
        if (value.contains("://")) {
            int lastSlash = value.lastIndexOf('/');
            if (lastSlash >= 0 && lastSlash < value.length() - 1) {
                return value.substring(lastSlash + 1);
            }
        }
        return value;
    }

    /** Extrai a extensão do nome do arquivo. Retorna "jpg" se não encontrar. */
    private static String extractExtension(String filename) {
        if (filename != null && filename.contains(".")) {
            return filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();
        }
        return "jpg";
    }
}
