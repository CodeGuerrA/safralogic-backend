package com.safralogic.backend.modules.soilanalysis.infrastructure.pdf;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

/**
 * Última cartada quando o PDF não é aceito nem depois de normalizado: rende
 * cada página como PNG e manda pela visão.
 *
 * Custa mais token e perde a camada de texto, por isso não é o caminho padrão —
 * é a queda. 150 DPI é o suficiente para tabela de laudo permanecer legível sem
 * inflar a imagem.
 */
@Slf4j
@Component
public class PdfPageRenderer {

    private static final float DPI = 150f;

    /** Teto de imagens por requisição na API. */
    public static final int MAX_PAGINAS = 20;

    public List<byte[]> renderPages(byte[] pdfBytes) {
        try (PDDocument documento = Loader.loadPDF(pdfBytes)) {
            PDFRenderer renderizador = new PDFRenderer(documento);
            int total = Math.min(documento.getNumberOfPages(), MAX_PAGINAS);

            if (documento.getNumberOfPages() > MAX_PAGINAS) {
                log.warn("Laudo com {} páginas: só as {} primeiras vão para a leitura",
                        documento.getNumberOfPages(), MAX_PAGINAS);
            }

            List<byte[]> paginas = new ArrayList<>(total);
            for (int i = 0; i < total; i++) {
                BufferedImage imagem = renderizador.renderImageWithDPI(i, DPI);
                ByteArrayOutputStream saida = new ByteArrayOutputStream();
                ImageIO.write(imagem, "png", saida);
                paginas.add(saida.toByteArray());
            }
            return paginas;

        } catch (Exception e) {
            throw new IllegalArgumentException(
                    "Não foi possível renderizar as páginas do PDF: " + e.getMessage(), e);
        }
    }
}
