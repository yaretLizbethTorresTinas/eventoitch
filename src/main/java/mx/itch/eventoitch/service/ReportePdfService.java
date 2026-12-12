package mx.itch.eventoitch.service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;

import mx.itch.eventoitch.model.Reporte;

/** PDF de reportes con membrete institucional (logos TecNM e ITCH) y tabla de resultados. */
@Service
public class ReportePdfService {

    private static final Color AZUL = new Color(0x1E, 0x3A, 0x8A);
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", new Locale("es", "MX"));

    private final ReporteService reportes;

    public ReportePdfService(ReporteService reportes) {
        this.reportes = reportes;
    }

    @SuppressWarnings("unchecked")
    public byte[] generar(Reporte r) {
        Map<String, Object> resumen = reportes.resumen(r);
        List<String> columnas = (List<String>) resumen.get("columnas");
        List<Map<String, Object>> filas = (List<Map<String, Object>>) resumen.get("filas");

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 40, 40, 120, 50);
        try {
            PdfWriter w = PdfWriter.getInstance(doc, out);
            w.setPageEvent(new Membrete());
            doc.open();

            Paragraph titulo = new Paragraph(r.getTipoReporte().getEtiqueta(), fuente(true, 18, AZUL));
            titulo.setSpacingAfter(2);
            doc.add(titulo);
            String filtros = r.getParametrosFiltro() == null || r.getParametrosFiltro().isBlank()
                    ? "Sin filtros" : r.getParametrosFiltro();
            Paragraph sub = new Paragraph(filtros + "  ·  Generado el " + FECHA.format(r.getFechaGeneracion()),
                    fuente(false, 9.5f, Color.GRAY));
            sub.setSpacingAfter(14);
            doc.add(sub);

            if (filas == null || filas.isEmpty()) {
                doc.add(new Paragraph("No hay datos para los filtros seleccionados.", fuente(false, 11, Color.DARK_GRAY)));
            } else {
                PdfPTable t = new PdfPTable(columnas.size() + 1);
                t.setWidthPercentage(100);
                float[] anchos = new float[columnas.size() + 1];
                anchos[0] = 3.2f;
                for (int i = 1; i < anchos.length; i++) {
                    anchos[i] = 1.2f;
                }
                t.setWidths(anchos);
                t.setHeaderRows(1);
                t.addCell(celda("Concepto", fuente(true, 10, Color.WHITE), AZUL, Element.ALIGN_LEFT));
                for (String c : columnas) {
                    t.addCell(celda(c, fuente(true, 10, Color.WHITE), AZUL, Element.ALIGN_CENTER));
                }
                boolean par = false;
                for (Map<String, Object> f : filas) {
                    Color fondo = par ? new Color(0xF1, 0xF5, 0xF9) : Color.WHITE;
                    par = !par;
                    Color marca = color(String.valueOf(f.get("color")));
                    PdfPCell etiqueta = celda("", fuente(true, 10, Color.BLACK), fondo, Element.ALIGN_LEFT);
                    Phrase fraseEtiqueta = new Phrase();
                    fraseEtiqueta.add(new Chunk("\u25A0  ", fuente(true, 10, marca)));
                    fraseEtiqueta.add(new Chunk(String.valueOf(f.get("etiqueta")), fuente(true, 10, Color.BLACK)));
                    etiqueta.setPhrase(fraseEtiqueta);
                    t.addCell(etiqueta);
                    for (Object v : (List<?>) f.get("valores")) {
                        t.addCell(celda(String.valueOf(v), fuente(false, 10, Color.BLACK), fondo, Element.ALIGN_CENTER));
                    }
                }
                doc.add(t);
            }
        } catch (DocumentException e) {
            throw new IllegalStateException("No se pudo generar el PDF del reporte", e);
        } finally {
            if (doc.isOpen()) {
                doc.close();
            }
        }
        return out.toByteArray();
    }

    private PdfPCell celda(String texto, Font f, Color fondo, int alineacion) {
        PdfPCell c = new PdfPCell(new Phrase(texto, f));
        c.setBackgroundColor(fondo);
        c.setHorizontalAlignment(alineacion);
        c.setVerticalAlignment(Element.ALIGN_MIDDLE);
        c.setPadding(7);
        c.setBorderColor(new Color(0xE2, 0xE8, 0xF0));
        return c;
    }

    private static Font fuente(boolean negrita, float tamano, Color color) {
        return FontFactory.getFont(negrita ? FontFactory.HELVETICA_BOLD : FontFactory.HELVETICA, tamano,
                negrita ? Font.BOLD : Font.NORMAL, color);
    }

    private static Color color(String hex) {
        try {
            return Color.decode(hex);
        } catch (RuntimeException e) {
            return AZUL;
        }
    }

    /** Membrete en cada página: logos, nombre de la institución y pie con número de página. */
    private class Membrete extends PdfPageEventHelper {
        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            PdfContentByte cb = writer.getDirectContent();
            Rectangle p = document.getPageSize();
            float w = p.getWidth();
            float h = p.getHeight();
            logo(cb, "/static/img/logo-tecnm.png", 40, h - 40 - 42, 42f * 1100 / 485, 42);
            logo(cb, "/static/img/logo-itch.png", w - 40 - 46, h - 38 - 46, 46, 46);
            ColumnText.showTextAligned(cb, Element.ALIGN_CENTER,
                    new Phrase("TECNOLÓGICO NACIONAL DE MÉXICO", fuente(true, 10, AZUL)), w / 2, h - 52, 0);
            ColumnText.showTextAligned(cb, Element.ALIGN_CENTER,
                    new Phrase("Instituto Tecnológico de Chilpancingo", fuente(false, 10, Color.DARK_GRAY)), w / 2, h - 66, 0);
            ColumnText.showTextAligned(cb, Element.ALIGN_CENTER,
                    new Phrase("EventoITCH · Gestión de eventos", fuente(false, 8.5f, Color.GRAY)), w / 2, h - 79, 0);
            cb.setColorStroke(AZUL);
            cb.setLineWidth(1.4f);
            cb.moveTo(40, h - 96);
            cb.lineTo(w - 40, h - 96);
            cb.stroke();
            ColumnText.showTextAligned(cb, Element.ALIGN_CENTER,
                    new Phrase("Página " + writer.getPageNumber(), fuente(false, 8.5f, Color.GRAY)), w / 2, 28, 0);
        }

        private void logo(PdfContentByte cb, String ruta, float x, float y, float ancho, float alto) {
            try (InputStream in = ReportePdfService.class.getResourceAsStream(ruta)) {
                if (in == null) {
                    return;
                }
                Image img = Image.getInstance(in.readAllBytes());
                img.scaleAbsolute(ancho, alto);
                img.setAbsolutePosition(x, y);
                cb.addImage(img);
            } catch (IOException | DocumentException e) {
                // sin logo
            }
        }
    }
}
