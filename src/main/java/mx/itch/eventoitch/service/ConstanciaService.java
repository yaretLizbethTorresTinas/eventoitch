package mx.itch.eventoitch.service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Image;
import com.lowagie.text.Phrase;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfWriter;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import mx.itch.eventoitch.dto.ConstanciaForm;
import mx.itch.eventoitch.exception.RecursoNoEncontradoException;
import mx.itch.eventoitch.exception.ReglaNegocioException;
import mx.itch.eventoitch.model.Agenda;
import mx.itch.eventoitch.model.Constancia;
import mx.itch.eventoitch.model.EstadoEvento;
import mx.itch.eventoitch.model.EstadoInscripcion;
import mx.itch.eventoitch.model.Evento;
import mx.itch.eventoitch.model.Inscripcion;
import mx.itch.eventoitch.model.TipoUsuario;
import mx.itch.eventoitch.model.Usuario;
import mx.itch.eventoitch.repository.AsistenciaRepository;
import mx.itch.eventoitch.repository.ConstanciaRepository;
import mx.itch.eventoitch.repository.EventoRepository;
import mx.itch.eventoitch.repository.InscripcionRepository;
import mx.itch.eventoitch.repository.UsuarioRepository;
import mx.itch.eventoitch.security.SesionActual;
import mx.itch.eventoitch.security.UsuarioActual;

/**
 * Constancias en PDF. Se emiten para eventos FINALIZADOS a quienes asistieron al porcentaje
 * mínimo de días de la edición (el año de la última fecha del evento). El PDF se genera al vuelo
 * con los datos guardados, usando el color de la categoría del evento.
 */
@Service
public class ConstanciaService {

    private static final Locale ES = Locale.forLanguageTag("es-MX");
    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("d 'de' MMMM", ES);
    private static final DateTimeFormatter COMPLETA = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", ES);
    private static final DateTimeFormatter DIA_SEMANA = DateTimeFormatter.ofPattern("EEEE d", ES);
    private static final DateTimeFormatter DIA_SEMANA_COMPLETA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy", ES);
    private static final DateTimeFormatter MES_ANIO = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", ES);

    private final ConstanciaRepository repo;
    private final EventoRepository eventoRepo;
    private final UsuarioRepository usuarioRepo;
    private final AsistenciaRepository asistenciaRepo;
    private final InscripcionRepository inscripcionRepo;
    private final Clock clock;
    private final SesionActual sesion;

    private static final String SIN_PERMISO = "No cuentas con los permisos necesarios";

    public ConstanciaService(ConstanciaRepository repo, EventoRepository eventoRepo, UsuarioRepository usuarioRepo,
            AsistenciaRepository asistenciaRepo, InscripcionRepository inscripcionRepo, Clock clock,
            SesionActual sesion) {
        this.repo = repo;
        this.eventoRepo = eventoRepo;
        this.usuarioRepo = usuarioRepo;
        this.asistenciaRepo = asistenciaRepo;
        this.inscripcionRepo = inscripcionRepo;
        this.clock = clock;
        this.sesion = sesion;
    }

    /** El organizador ve todas las constancias; cada persona, solo las suyas. */
    public List<Constancia> listar() {
        if (sesion.esOrganizador()) {
            return repo.findByEstatusOrderByFechaEmisionDesc(1);
        }
        Long yo = sesion.actual().map(UsuarioActual::getId).orElse(-1L);
        return repo.findByEstudianteIdAndEstatusOrderByFechaEmisionDesc(yo, 1);
    }

    /** Solo el organizador o la persona a quien pertenece pueden ver o descargar la constancia. */
    public Constancia obtenerConAcceso(Long id) {
        Constancia c = obtener(id);
        boolean suya = sesion.actual().map(UsuarioActual::getId).filter(x -> x.equals(c.getEstudiante().getId())).isPresent();
        if (!sesion.esOrganizador() && !suya) {
            throw new AccessDeniedException(SIN_PERMISO);
        }
        return c;
    }

    private void exigirOrganizador() {
        if (!sesion.esOrganizador()) {
            throw new AccessDeniedException(SIN_PERMISO);
        }
    }

    public Constancia obtener(Long id) {
        return repo.findById(id).filter(Constancia::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Constancia no encontrada"));
    }

    public List<Evento> eventosFinalizados() {
        return eventoRepo.findByEstadoAndEstatus(EstadoEvento.FINALIZADO, 1);
    }

    @Transactional
    public Constancia emitir(ConstanciaForm f) {
        exigirOrganizador();
        Evento evento = eventoRepo.findById(f.getEventoId()).filter(Evento::isActivo)
                .orElseThrow(() -> new ReglaNegocioException("eventoId", "El evento seleccionado no existe"));
        Usuario estudiante = usuarioRepo.findById(f.getEstudianteId())
                .filter(u -> u.isActivo() && u.getTipoUsuario() != TipoUsuario.ADMINISTRADOR
                        && u.getTipoUsuario() != TipoUsuario.ORGANIZADOR)
                .orElseThrow(() -> new ReglaNegocioException("estudianteId", "La persona no existe"));
        return emitirInterno(evento, estudiante);
    }

    /** Emite la constancia a todos los inscritos que cumplan con la asistencia. @return cuántas se emitieron. */
    @Transactional
    public int emitirMasiva(Long eventoId) {
        exigirOrganizador();
        Evento evento = eventoRepo.findById(eventoId).filter(Evento::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Evento no encontrado"));
        if (evento.getEstado() != EstadoEvento.FINALIZADO) {
            throw new ReglaNegocioException("Solo se emiten constancias de eventos finalizados");
        }
        int total = 0;
        for (Inscripcion i : inscripcionRepo.findByEventoIdAndEstadoAndEstatusOrderByFechaInscripcionAsc(eventoId,
                EstadoInscripcion.INSCRITO, 1)) {
            try {
                emitirInterno(evento, i.getEstudiante());
                total++;
            } catch (ReglaNegocioException ignorada) {
                // no cumple con la asistencia mínima: se omite
            }
        }
        return total;
    }

    private Constancia emitirInterno(Evento evento, Usuario estudiante) {
        if (evento.getEstado() != EstadoEvento.FINALIZADO) {
            throw new ReglaNegocioException("eventoId", "Solo se emiten constancias de eventos finalizados");
        }
        List<LocalDate> dias = diasDeEdicion(evento);
        if (dias.isEmpty()) {
            throw new ReglaNegocioException("eventoId", "El evento no tiene sesiones registradas");
        }
        int edicion = dias.get(0).getYear();
        Set<LocalDate> asistidos = asistenciaRepo
                .findByEventoIdAndEstudianteIdAndEstatusAndAsistio(evento.getId(), estudiante.getId(), 1, true).stream()
                .map(a -> a.getFechaHoraEntrada().toLocalDate()).filter(dias::contains).collect(Collectors.toSet());
        double porcentajeMinimo = evento.getPorcentajeAsistenciaMinima();
        double porcentaje = asistidos.size() * 100.0 / dias.size();
        if (asistidos.isEmpty() || porcentaje < porcentajeMinimo) {
            throw new ReglaNegocioException("estudianteId", estudiante.getNombreCompleto() + " asistió a "
                    + asistidos.size() + " de " + dias.size() + " días; se requiere al menos "
                    + Math.round(porcentajeMinimo) + "%");
        }
        // Una constancia por edición: si ya existe, se reutiliza
        Optional<Constancia> previa = repo
                .findByEventoIdAndEstudianteIdAndEstatus(evento.getId(), estudiante.getId(), 1).stream()
                .filter(c -> c.getFolioUnico().startsWith("ITCH-" + edicion + "-")).findFirst();
        if (previa.isPresent()) {
            return previa.get();
        }
        Constancia c = new Constancia();
        c.setEstudiante(estudiante);
        c.setEvento(evento);
        c.setFolioUnico(nuevoFolio(edicion));
        c.setFechaEmision(LocalDateTime.now(clock));
        c.setPlantillaUsada("CLASICA");
        c = repo.saveAndFlush(c);
        c.setUrlDocumentoPdf("/constancias/" + c.getId() + "/pdf");
        return repo.save(c);
    }

    @Transactional
    public void eliminar(Long id) {
        exigirOrganizador();
        Constancia c = obtener(id);
        c.setEstatus(0);
        repo.save(c);
    }

    // ------------------------------------------------------------------ PDF

    @Transactional(readOnly = true)
    public byte[] generarPdf(Long id) {
        Constancia c = obtener(id);
        Evento ev = c.getEvento();
        Color color = parsearColor(ev.getCategoria().getColorIdentificador());
        Color suave = mezclarConBlanco(color, 0.90);
        Color medio = mezclarConBlanco(color, 0.60);
        Color marino = new Color(31, 42, 68);
        Color gris = new Color(90, 100, 120);
        List<LocalDate> dias = diasDeEdicion(ev);
        long asistidos = asistenciaRepo
                .findByEventoIdAndEstudianteIdAndEstatusAndAsistio(ev.getId(), c.getEstudiante().getId(), 1, true)
                .stream().map(a -> a.getFechaHoraEntrada().toLocalDate()).filter(dias::contains).distinct().count();

        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4.rotate(), 0, 0, 0, 0);
        try {
            PdfWriter writer = PdfWriter.getInstance(doc, salida);
            doc.open();
            doc.add(new Paragraph(" ")); // asegura la página; todo lo demás se dibuja en posición fija
            float w = doc.getPageSize().getWidth();
            float h = doc.getPageSize().getHeight();
            PdfContentByte cb = writer.getDirectContent();

            // Fondo y marcos con el color de la categoría
            cb.setColorFill(suave);
            cb.circle(w - 30, h - 10, 150);
            cb.fill();
            cb.circle(30, 10, 120);
            cb.fill();
            cb.setColorStroke(color);
            cb.setLineWidth(3f);
            cb.roundRectangle(20, 20, w - 40, h - 40, 10);
            cb.stroke();
            cb.setColorStroke(medio);
            cb.setLineWidth(0.7f);
            cb.roundRectangle(28, 28, w - 56, h - 56, 6);
            cb.stroke();

            // Encabezado: logos del TecNM (izquierda) y del ITCH (derecha)
            colocarLogo(cb, "/static/img/logo-tecnm.png", 50, h - 48 - 54, 54f * 1100 / 485, 54);
            colocarLogo(cb, "/static/img/logo-itch.png", w - 50 - 62, h - 46 - 62, 62, 62);
            centrar(cb, "TECNOLÓGICO NACIONAL DE MÉXICO", fuente(true, 13, marino), w / 2, h - 68);
            centrar(cb, "Instituto Tecnológico de Chilpancingo", fuente(true, 17, color), w / 2, h - 88);
            centrar(cb, "EventoITCH · Gestión de eventos institucionales", fuente(false, 9, gris), w / 2, h - 104);
            cb.setColorStroke(color);
            cb.setLineWidth(1.5f);
            cb.moveTo(50, h - 125);
            cb.lineTo(w - 50, h - 125);
            cb.stroke();
            cb.setLineWidth(4f);
            cb.moveTo(w / 2 - 40, h - 125);
            cb.lineTo(w / 2 + 40, h - 125);
            cb.stroke();

            // Cuerpo
            centrar(cb, "CONSTANCIA", fuente(true, 46, color), w / 2, h - 185);
            centrar(cb, "D E   P A R T I C I P A C I Ó N", fuente(false, 11, gris), w / 2, h - 205);
            centrar(cb, "Se otorga la presente a", fuente(false, 13, gris), w / 2, h - 240);
            centrar(cb, c.getEstudiante().getNombreCompleto().toUpperCase(ES), fuente(true, 30, marino), w / 2, h - 280);
            cb.setColorStroke(medio);
            cb.setLineWidth(1f);
            cb.moveTo(w / 2 - 260, h - 292);
            cb.lineTo(w / 2 + 260, h - 292);
            cb.stroke();
            centrar(cb, "por su participación en el evento", fuente(false, 13, gris), w / 2, h - 318);

            // Título del evento (puede ocupar dos líneas)
            Paragraph titulo = new Paragraph(ev.getTitulo(), fuente(true, 21, color));
            titulo.setAlignment(Element.ALIGN_CENTER);
            titulo.setLeading(24);
            ColumnText ct = new ColumnText(cb);
            ct.setSimpleColumn(70, h - 378, w - 70, h - 326);
            ct.addElement(titulo);
            ct.go();

            // Categoría (etiqueta con el color)
            Font fCat = fuente(true, 10, Color.WHITE);
            String textoCategoria = "Categoría: " + ev.getCategoria().getNombre();
            float anchoCat = fCat.getBaseFont().getWidthPoint(textoCategoria, 10) + 26;
            cb.setColorFill(color);
            cb.roundRectangle(w / 2 - anchoCat / 2, h - 404, anchoCat, 20, 10);
            cb.fill();
            centrar(cb, textoCategoria, fCat, w / 2, h - 398);

            centrar(cb, textoFechas(dias), fuente(false, 13, gris), w / 2, h - 428);
            if (!dias.isEmpty()) {
                centrar(cb, "con asistencia a " + asistidos + " de " + dias.size()
                        + (dias.size() == 1 ? " sesión" : " sesiones"), fuente(false, 11, gris), w / 2, h - 446);
            }

            // Firma del organizador
            cb.setColorStroke(marino);
            cb.setLineWidth(0.8f);
            cb.moveTo(80, 118);
            cb.lineTo(290, 118);
            cb.stroke();
            centrar(cb, ev.getOrganizador().getNombreCompleto(), fuente(true, 10, marino), 185, 104);
            centrar(cb, "Organizador del evento", fuente(false, 9, gris), 185, 92);

            // Código QR con el folio y lugar/fecha de emisión
            colocarQr(cb, c.getFolioUnico(), w - 50 - 76, 52, 76);
            centrar(cb, "Chilpancingo de los Bravo, Guerrero, a " + COMPLETA.format(c.getFechaEmision()),
                    fuente(false, 11, gris), w / 2, 70);
            centrar(cb, "Folio: " + c.getFolioUnico() + "  ·  El código QR contiene el folio de esta constancia",
                    fuente(false, 8, gris), w / 2, 50);
            doc.close();
        } catch (DocumentException e) {
            throw new IllegalStateException("No se pudo generar la constancia en PDF", e);
        }
        return salida.toByteArray();
    }

    private Font fuente(boolean negrita, float tamano, Color color) {
        return FontFactory.getFont(negrita ? FontFactory.HELVETICA_BOLD : FontFactory.HELVETICA, tamano,
                negrita ? Font.BOLD : Font.NORMAL, color);
    }

    private void centrar(PdfContentByte cb, String texto, Font fuente, float x, float y) {
        ColumnText.showTextAligned(cb, Element.ALIGN_CENTER, new Phrase(texto, fuente), x, y, 0);
    }

    /** Dibuja un logo guardado en static/img; si no se encuentra, la constancia se genera sin él. */
    private void colocarLogo(PdfContentByte cb, String ruta, float x, float y, float ancho, float alto) {
        try (InputStream in = getClass().getResourceAsStream(ruta)) {
            if (in == null) {
                return;
            }
            Image logo = Image.getInstance(in.readAllBytes());
            logo.scaleAbsolute(ancho, alto);
            logo.setAbsolutePosition(x, y);
            cb.addImage(logo);
        } catch (IOException | DocumentException e) {
            // sin logo
        }
    }

    private void colocarQr(PdfContentByte cb, String contenido, float x, float y, float lado) {
        try {
            BitMatrix matriz = new QRCodeWriter().encode(contenido, BarcodeFormat.QR_CODE, 240, 240,
                    Map.of(EncodeHintType.MARGIN, 1));
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matriz, "PNG", png);
            Image qr = Image.getInstance(png.toByteArray());
            qr.scaleAbsolute(lado, lado);
            qr.setAbsolutePosition(x, y);
            cb.addImage(qr);
        } catch (WriterException | IOException | DocumentException e) {
            // sin QR
        }
    }

    /** Fechas de la edición: "los días lunes 2, martes 3 y miércoles 4 de diciembre de 2026". */
    private String textoFechas(List<LocalDate> dias) {
        if (dias.isEmpty()) {
            return "";
        }
        LocalDate primero = dias.get(0);
        LocalDate ultimo = dias.get(dias.size() - 1);
        if (dias.size() == 1) {
            return "realizado el " + DIA_SEMANA_COMPLETA.format(primero);
        }
        boolean mismoMes = primero.getYear() == ultimo.getYear() && primero.getMonth() == ultimo.getMonth();
        if (mismoMes && dias.size() <= 5) {
            List<String> partes = dias.stream().map(d -> DIA_SEMANA.format(d)).toList();
            String lista = String.join(", ", partes.subList(0, partes.size() - 1)) + " y " + partes.get(partes.size() - 1);
            return "los días " + lista + " de " + MES_ANIO.format(primero);
        }
        return "realizado del " + DIA_MES.format(primero) + " al " + COMPLETA.format(ultimo);
    }

    // ------------------------------------------------------------------ utilidades

    /** Días de la edición vigente: las fechas reservadas del año de la última sesión. */
    private List<LocalDate> diasDeEdicion(Evento evento) {
        LocalDate ultima = evento.getUltimaFecha();
        if (ultima == null) {
            return List.of();
        }
        return evento.getAgendasVigentes().stream().map(Agenda::getFecha).filter(d -> d.getYear() == ultima.getYear())
                .distinct().sorted().toList();
    }

    private String nuevoFolio(int edicion) {
        String folio;
        do {
            folio = "ITCH-" + edicion + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        } while (repo.existsByFolioUnico(folio));
        return folio;
    }

    private Color parsearColor(String hex) {
        try {
            return Color.decode(hex);
        } catch (Exception e) {
            return new Color(13, 110, 253);
        }
    }

    private Color mezclarConBlanco(Color c, double proporcion) {
        int r = (int) Math.round(c.getRed() + (255 - c.getRed()) * proporcion);
        int g = (int) Math.round(c.getGreen() + (255 - c.getGreen()) * proporcion);
        int b = (int) Math.round(c.getBlue() + (255 - c.getBlue()) * proporcion);
        return new Color(r, g, b);
    }
}
