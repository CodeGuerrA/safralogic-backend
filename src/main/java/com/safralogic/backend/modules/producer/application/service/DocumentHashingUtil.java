package com.safralogic.backend.modules.producer.application.service;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.producer.domain.enums.DocumentType;

import lombok.extern.slf4j.Slf4j;

/**
 * Utilitário de hash e mascaramento de documentos (CPF/CNPJ) para conformidade com LGPD.
 *
 * Utiliza HMAC-SHA256 com pepper para proteger os documentos armazenados.
 * O pepper nunca é persistido no banco, tornando os hashes irreversíveis
 * mesmo em caso de vazamento do banco de dados.
 */
@Slf4j
@Component
public class DocumentHashingUtil {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final String CPF_MASK = "***.***.***-**";
    private static final String CNPJ_MASK = "**.***.***/****-**";

    @Value("${app.security.document-pepper}")
    private String pepper;

    /**
     * Aplica HMAC-SHA256 com pepper no documento informado.
     * O documento é normalizado (apenas dígitos) antes do hashing,
     * garantindo que "123.456.789-09" e "12345678909" gerem o mesmo hash.
     *
     * @param document CPF ou CNPJ (com ou sem formatação)
     * @return hash hexadecimal de 64 caracteres
     */
    public String hash(String document) {
        String normalized = document.replaceAll("[^\\d]", "");
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            SecretKeySpec keySpec = new SecretKeySpec(pepper.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM);
            mac.init(keySpec);
            byte[] result = mac.doFinal(normalized.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(result);
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            log.error("Falha ao aplicar hash no documento", e);
            throw new IllegalStateException("Falha ao aplicar hash no documento", e);
        }
    }

    /**
     * Retorna a máscara de exibição baseada no tipo de documento.
     *
     * @param documentType CPF ou CNPJ
     * @return string mascarada para exibição
     */
    public static String mask(DocumentType documentType) {
        return documentType == DocumentType.CPF ? CPF_MASK : CNPJ_MASK;
    }
}
