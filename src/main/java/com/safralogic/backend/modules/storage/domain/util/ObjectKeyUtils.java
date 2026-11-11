package com.safralogic.backend.modules.storage.domain.util;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDate;

import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * Utilitário para geração e extração de objectKeys do storage (SeaweedFS).
 *
 * ObjectKey é o caminho do arquivo dentro do bucket, ex: "fotos-21-03-2026-3f2a...-9c1e.jpg".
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
     * Exemplo: generate(StorageFolder.REPORTS, "laudo-visita.pdf")
     * Resultado: "relatorios-2026-03-21-laudo-visita.pdf"
     *
     * @param folder   pasta de destino no bucket
     * @param filename nome do arquivo com extensão
     */
    public static String generate(StorageFolder folder, String filename) {
        String date = nowDate().format(DATE_FORMATTER);
        return folder.prefix() + date + "-" + filename;
    }

    /**
     * Gera um objectKey único para fotos. A extensão é extraída do nome original.
     *
     * Exemplo: generatePhoto(StorageFolder.PHOTOS, "foto.jpg")
     * Resultado: "fotos-21-03-2026-3f2a...-9c1e.jpg"
     *
     * O UUID substitui a posição da foto na visita: com ela, a primeira foto de duas
     * visitas no mesmo dia tinha a mesma chave e sobrescrevia a outra no storage, e
     * a chave era fácil de adivinhar (SEC-02).
     *
     * @param folder           pasta de destino no bucket
     * @param originalFilename nome original do arquivo enviado pelo cliente
     */
    public static String generatePhoto(StorageFolder folder, String originalFilename) {
        String date = nowDate().format(PHOTO_DATE_FORMATTER);
        String extension = extractExtension(originalFilename);
        return folder.prefix() + date + "-" + UUID.randomUUID() + "." + extension;
    }

    /**
     * Extrai o objectKey de uma URL completa do storage.
     * Se o valor já for um objectKey puro, retorna como está.
     *
     * Exemplo: "http://seaweedfs:8333/safralogic/fotos-21-03-2026-3f2a...-9c1e.jpg" → "fotos-21-03-2026-3f2a...-9c1e.jpg"
     * (a chave não tem barra: vale o que vem depois da última)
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
            String extension = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();
            // Vem do cliente: só letras e números, para barra ou ponto não entrarem na chave.
            if (extension.matches("[a-z0-9]{1,5}")) {
                return extension;
            }
        }
        return "jpg";
    }
}
