package com.safralogic.backend.modules.soilanalysis.infrastructure.pdf;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

/**
 * Põe o PDF do laudo em forma antes de mandar ao modelo.
 *
 * Laboratório entrega o arquivo como o sistema dele gera, e isso inclui defeito
 * estrutural: BOM UTF-8 antes do %PDF, xref apontando errado, EOF truncado. A
 * API do modelo recusa qualquer um deles com "The PDF specified was not valid"
 * — foi o que aconteceu com um laudo real de laboratório da rede ROLAS.
 *
 * O PDFBox é tolerante na leitura e regrava o arquivo já consistente, então
 * carregar e salvar resolve a família toda de uma vez, em vez de tratar defeito
 * por defeito.
 */
@Slf4j
@Component
public class PdfNormalizer {

    private static final byte[] CABECALHO = { '%', 'P', 'D', 'F' };

    /** Só procura o cabeçalho no começo: mais que isso não é PDF com lixo, é outra coisa. */
    private static final int LIMITE_BUSCA_CABECALHO = 1024;

    public byte[] normalize(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new IllegalArgumentException("Arquivo vazio: nada a normalizar");
        }

        byte[] semLixo = removerLixoAntesDoCabecalho(bytes);

        try (PDDocument documento = Loader.loadPDF(semLixo);
                ByteArrayOutputStream saida = new ByteArrayOutputStream()) {

            // Laudo costuma vir com dicionário de criptografia: não pede senha para
            // abrir, só carrega restrição de cópia/impressão. O PDFBox abre, mas
            // recusa REGRAVAR enquanto a segurança estiver lá. Como o documento
            // abriu sem senha, remover a restrição é o que permite reserializar.
            // PDF que exige senha de usuário nem chega aqui: o Loader já lança.
            if (documento.isEncrypted()) {
                log.info("Laudo com restrições de segurança; removendo para poder reserializar");
                documento.setAllSecurityToBeRemoved(true);
            }

            documento.save(saida);
            log.debug("PDF normalizado: {} -> {} bytes, {} páginas",
                    bytes.length, saida.size(), documento.getNumberOfPages());
            return saida.toByteArray();

        } catch (InvalidPasswordException e) {
            // Este não tem contorno: sem a senha, ninguém lê — nem nós, nem o modelo.
            throw new IllegalArgumentException(
                    "PDF protegido por senha. Peça ao laboratório uma via sem senha.", e);

        } catch (Exception e) {
            throw new IllegalArgumentException(
                    "PDF ilegível, mesmo após normalização: " + e.getMessage(), e);
        }
    }

    private byte[] removerLixoAntesDoCabecalho(byte[] bytes) {
        int inicio = posicaoDoCabecalho(bytes);
        if (inicio < 0) {
            throw new IllegalArgumentException(
                    "Arquivo não é PDF: cabeçalho %PDF não encontrado no início");
        }
        return inicio == 0 ? bytes : Arrays.copyOfRange(bytes, inicio, bytes.length);
    }

    private int posicaoDoCabecalho(byte[] bytes) {
        int limite = Math.min(bytes.length - CABECALHO.length, LIMITE_BUSCA_CABECALHO);
        for (int i = 0; i <= limite; i++) {
            if (comecaComCabecalho(bytes, i)) {
                return i;
            }
        }
        return -1;
    }

    private boolean comecaComCabecalho(byte[] bytes, int posicao) {
        for (int j = 0; j < CABECALHO.length; j++) {
            if (bytes[posicao + j] != CABECALHO[j]) {
                return false;
            }
        }
        return true;
    }
}
