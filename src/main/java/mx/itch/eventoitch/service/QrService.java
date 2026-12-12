package mx.itch.eventoitch.service;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import mx.itch.eventoitch.exception.RecursoNoEncontradoException;
import mx.itch.eventoitch.model.Agenda;
import mx.itch.eventoitch.model.CodigoQr;
import mx.itch.eventoitch.model.EstadoDisponibilidad;
import mx.itch.eventoitch.model.Evento;
import mx.itch.eventoitch.model.Inscripcion;
import mx.itch.eventoitch.repository.AgendaRepository;
import mx.itch.eventoitch.repository.CodigoQrRepository;

/**
 * Generación y verificación de códigos QR.
 *
 * El contenido del QR es: base64url(inscripcionId:uuid) + "." + HMAC-SHA256(secreto, payload).
 * La firma impide fabricar códigos; además cada código se busca en la base de datos.
 * La vigencia (fechaExpiracion) es el fin de la última sesión del evento.
 */
@Service
public class QrService {

    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();

    private final CodigoQrRepository repo;
    private final AgendaRepository agendaRepo;
    private final Clock clock;

    @Value("${eventoitch.qr.secreto}")
    private String secreto;

    @Value("${eventoitch.qr.tolerancia-minutos:30}")
    private long toleranciaMinutos;

    public QrService(CodigoQrRepository repo, AgendaRepository agendaRepo, Clock clock) {
        this.repo = repo;
        this.agendaRepo = agendaRepo;
        this.clock = clock;
    }

    public CodigoQr obtenerPorInscripcion(Long inscripcionId) {
        return repo.findByInscripcionId(inscripcionId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Esta inscripción no tiene código QR"));
    }

    /**
     * Sesión de hoy en la que el QR está disponible para su dueño: desde la tolerancia (30 min) antes de
     * iniciar y hasta la hora de terminación.
     */
    public Optional<Agenda> sesionDisponible(Evento evento) {
        LocalDateTime ahora = LocalDateTime.now(clock);
        LocalDate hoy = ahora.toLocalDate();
        return agendaRepo.findByEventoIdAndFechaAndEstatusAndEstadoDisponibilidad(evento.getId(), hoy, 1,
                EstadoDisponibilidad.RESERVADO).stream()
                .filter(a -> !ahora.isBefore(a.getInicio().minusMinutes(toleranciaMinutos)) && !ahora.isAfter(a.getFin()))
                .findFirst();
    }

    /** Momento desde el cual estará disponible el QR de la siguiente sesión (null si no quedan sesiones). */
    public LocalDateTime disponibleDesde(Evento evento) {
        Agenda proxima = evento.proximaSesion(LocalDateTime.now(clock));
        return proxima == null ? null : proxima.getInicio().minusMinutes(toleranciaMinutos);
    }

    public long getToleranciaMinutos() {
        return toleranciaMinutos;
    }

    /** Imagen PNG del código (para descargarlo). */
    public byte[] imagenPng(CodigoQr qr) {
        String b64 = qr.getQrImagenBase64();
        int coma = b64.indexOf(',');
        return Base64.getDecoder().decode(coma >= 0 ? b64.substring(coma + 1) : b64);
    }

    /** Genera (o regenera) el QR de una inscripción confirmada. */
    @Transactional
    public CodigoQr generar(Inscripcion inscripcion) {
        CodigoQr qr = repo.findByInscripcionId(inscripcion.getId()).orElseGet(CodigoQr::new);
        String codigo = firmar(inscripcion.getId());
        LocalDateTime ahora = LocalDateTime.now(clock);
        qr.setInscripcion(inscripcion);
        qr.setCodigoHash(codigo);
        qr.setQrImagenBase64(imagenBase64(codigo));
        qr.setFechaGeneracion(ahora);
        qr.setFechaExpiracion(calcularExpiracion(inscripcion.getEvento(), ahora));
        qr.setFueUsado(false);
        qr.setEstatus(1);
        return repo.save(qr);
    }

    /** Ajusta la vigencia de los QR cuando se agregan, mueven o quitan fechas del evento. */
    @Transactional
    public void recalcularExpiracion(Evento evento) {
        agendaRepo.findFirstByEventoIdAndEstatusAndEstadoDisponibilidadOrderByFechaDescHoraFinDesc(evento.getId(), 1,
                EstadoDisponibilidad.RESERVADO)
                .ifPresent(a -> repo.actualizarExpiracionPorEvento(evento.getId(), a.getFin()));
    }

    private LocalDateTime calcularExpiracion(Evento evento, LocalDateTime ahora) {
        return agendaRepo.findFirstByEventoIdAndEstatusAndEstadoDisponibilidadOrderByFechaDescHoraFinDesc(
                evento.getId(), 1, EstadoDisponibilidad.RESERVADO).map(a -> a.getFin()).orElse(ahora.plusDays(1));
    }

    /** Verifica que el código haya sido firmado por este sistema (no consulta la base de datos). */
    public boolean firmaValida(String codigo) {
        if (codigo == null) {
            return false;
        }
        int punto = codigo.lastIndexOf('.');
        if (punto <= 0 || punto == codigo.length() - 1) {
            return false;
        }
        String payload = codigo.substring(0, punto);
        String firma = codigo.substring(punto + 1);
        return MessageDigest.isEqual(hmac(payload).getBytes(StandardCharsets.UTF_8),
                firma.getBytes(StandardCharsets.UTF_8));
    }

    private String firmar(Long inscripcionId) {
        String payload = B64.encodeToString((inscripcionId + ":" + UUID.randomUUID()).getBytes(StandardCharsets.UTF_8));
        return payload + "." + hmac(payload);
    }

    private String hmac(String datos) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secreto.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return B64.encodeToString(mac.doFinal(datos.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo firmar el código QR", e);
        }
    }

    private String imagenBase64(String contenido) {
        try {
            BitMatrix matriz = new QRCodeWriter().encode(contenido, BarcodeFormat.QR_CODE, 320, 320,
                    Map.of(EncodeHintType.MARGIN, 1, EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M));
            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matriz, "PNG", salida);
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(salida.toByteArray());
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo generar la imagen del código QR", e);
        }
    }
}
