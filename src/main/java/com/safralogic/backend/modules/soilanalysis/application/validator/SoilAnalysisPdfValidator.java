package com.safralogic.backend.modules.soilanalysis.application.validator;

import java.io.IOException;
import java.io.InputStream;

import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisBusinessException;
import com.safralogic.backend.modules.soilanalysis.domain.enums.SoilAnalysisErrorCode;

import lombok.extern.slf4j.Slf4j;

/**
 * Confere o laudo: tipo declarado PDF, tamanho (teto de negócio de 15 MB, abaixo do limite do
 * servlet) e a assinatura {@code %PDF} nos primeiros bytes. O Content-Type vem do cliente e se
 * falsifica; a assinatura é o que prova que o arquivo é PDF.
 */
@Slf4j
@Component
public class SoilAnalysisPdfValidator {

    private static final String PDF_CONTENT_TYPE = "application/pdf";
    /** Teto de negócio do laudo; o anexo do chat usa o mesmo valor. */
    public static final long MAX_BYTES = 15L * 1024 * 1024;

    private static final byte[] UTF8_BOM = { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF };
    private static final byte[] PDF_SIGNATURE = { '%', 'P', 'D', 'F' };

    public void validate(MultipartFile file) {
        String contentType = file.getContentType();
        if (!PDF_CONTENT_TYPE.equals(contentType)) {
            log.warn("Tipo de arquivo inválido: contentType={}", contentType);
            throw new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_INVALID_FILE_TYPE,
                    "Tipo de arquivo inválido: " + contentType + ". Apenas PDF é aceito.");
        }
        if (file.getSize() > MAX_BYTES) {
            log.warn("Laudo acima do teto: size={}", file.getSize());
            throw new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_FILE_TOO_LARGE,
                    "Laudo com " + file.getSize() + " bytes passa do teto de 15 MB.");
        }
        if (!startsWithPdfSignature(file)) {
            log.warn("Arquivo declarado PDF sem a assinatura %PDF");
            throw new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_INVALID_FILE_TYPE,
                    "O arquivo não é um PDF válido (assinatura %PDF ausente).");
        }
    }

    /** Aceita o BOM UTF-8 antes de %PDF: existe laudo real gerado assim. */
    private boolean startsWithPdfSignature(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            byte[] header = in.readNBytes(UTF8_BOM.length + PDF_SIGNATURE.length);
            int offset = startsWith(header, 0, UTF8_BOM) ? UTF8_BOM.length : 0;
            return startsWith(header, offset, PDF_SIGNATURE);
        } catch (IOException e) {
            throw new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_UPLOAD_FAILED,
                    "Não foi possível ler o laudo enviado", e);
        }
    }

    private static boolean startsWith(byte[] data, int offset, byte[] prefix) {
        if (data.length < offset + prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (data[offset + i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }
}
