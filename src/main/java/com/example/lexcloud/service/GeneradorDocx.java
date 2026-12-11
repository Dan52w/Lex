package com.example.lexcloud.service;

import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageMar;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSectPr;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;

/**
 * Construye el .docx de un documento generado desde plantilla (V13)
 * con Apache POI XWPF, la misma librería del Excel (poi-ooxml ya es
 * dependencia; no se añade ninguna).
 *
 * <p>Formato sobrio de documento jurídico: título de la plantilla en
 * negrita y centrado, cuerpo justificado en Calibri 11 con
 * interlineado 1.15, márgenes de 2,5 cm. Cada salto de línea del
 * contenido es un párrafo; las líneas en blanco se conservan como
 * separación (máximo una seguida, para que una plantilla con huecos
 * grandes no genere páginas vacías). El abogado lo descarga y lo
 * ajusta en Word: por eso .docx editable y no PDF.</p>
 */
public final class GeneradorDocx {

    private GeneradorDocx() {
    }

    private static final String FUENTE = "Calibri";
    private static final double TAMANO_TITULO = 14;
    private static final double TAMANO_CUERPO = 11;
    /** 2,5 cm en twips (1 cm ≈ 567 twips). */
    private static final long MARGEN_TWIPS = 1418;

    /**
     * @param titulo    nombre de la plantilla (encabezado del documento)
     * @param contenido texto ya renderizado (variables reemplazadas)
     * @return bytes del .docx
     * @throws IllegalStateException si POI no puede escribir el archivo
     *                               (no debería pasar con texto plano)
     */
    public static byte[] generar(String titulo, String contenido) {
        try (XWPFDocument documento = new XWPFDocument();
             ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            aplicarMargenes(documento);

            if (titulo != null && !titulo.isBlank()) {
                XWPFParagraph encabezado = documento.createParagraph();
                encabezado.setAlignment(ParagraphAlignment.CENTER);
                encabezado.setSpacingAfter(240);
                XWPFRun run = encabezado.createRun();
                run.setText(titulo.trim());
                run.setBold(true);
                run.setFontFamily(FUENTE);
                run.setFontSize(TAMANO_TITULO);
            }

            String texto = contenido == null ? "" : contenido.replace("\r\n", "\n");
            boolean anteriorEnBlanco = true; // recorta blancos iniciales
            for (String linea : texto.split("\n", -1)) {
                if (linea.isBlank()) {
                    if (anteriorEnBlanco) {
                        continue;
                    }
                    anteriorEnBlanco = true;
                    XWPFParagraph blanco = documento.createParagraph();
                    blanco.setSpacingAfter(0);
                    continue;
                }
                anteriorEnBlanco = false;
                XWPFParagraph parrafo = documento.createParagraph();
                parrafo.setAlignment(ParagraphAlignment.BOTH);
                parrafo.setSpacingBetween(1.15);
                parrafo.setSpacingAfter(120);
                XWPFRun run = parrafo.createRun();
                run.setText(linea.trim());
                run.setFontFamily(FUENTE);
                run.setFontSize(TAMANO_CUERPO);
            }

            documento.write(salida);
            return salida.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo generar el documento Word.", e);
        }
    }

    private static void aplicarMargenes(XWPFDocument documento) {
        CTSectPr sectPr = documento.getDocument().getBody().addNewSectPr();
        CTPageMar margenes = sectPr.addNewPgMar();
        BigInteger margen = BigInteger.valueOf(MARGEN_TWIPS);
        margenes.setTop(margen);
        margenes.setBottom(margen);
        margenes.setLeft(margen);
        margenes.setRight(margen);
    }
}
