package mx.itch.eventoitch.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mx.itch.eventoitch.model.EstadoInscripcion;
import mx.itch.eventoitch.model.Evento;
import mx.itch.eventoitch.model.Inscripcion;
import mx.itch.eventoitch.model.Notificacion;
import mx.itch.eventoitch.model.TipoNotificacion;
import mx.itch.eventoitch.model.Usuario;
import mx.itch.eventoitch.repository.InscripcionRepository;
import mx.itch.eventoitch.repository.NotificacionRepository;
import mx.itch.eventoitch.security.SesionActual;
import mx.itch.eventoitch.security.UsuarioActual;

@Service
public class NotificacionService {

    private static final Logger log = LoggerFactory.getLogger(NotificacionService.class);

    private final NotificacionRepository repo;
    private final InscripcionRepository inscripcionRepo;
    private final ObjectProvider<JavaMailSender> mailSender;
    private final Clock clock;
    private final SesionActual sesion;

    @Value("${eventoitch.mail.enabled:false}")
    private boolean correoActivo;

    @Value("${eventoitch.mail.from:no-reply@itchilpancingo.edu.mx}")
    private String remitente;

    public NotificacionService(NotificacionRepository repo, InscripcionRepository inscripcionRepo,
            ObjectProvider<JavaMailSender> mailSender, Clock clock, SesionActual sesion) {
        this.repo = repo;
        this.inscripcionRepo = inscripcionRepo;
        this.mailSender = mailSender;
        this.clock = clock;
        this.sesion = sesion;
    }

    private Long yo() {
        return sesion.actual().map(UsuarioActual::getId)
                .orElseThrow(() -> new AccessDeniedException("No cuentas con los permisos necesarios"));
    }

    /** Cada persona consulta únicamente sus propias notificaciones. */
    public List<Notificacion> listar() {
        return repo.findByUsuarioIdAndEstatusOrderByFechaEnvioDesc(yo(), 1);
    }

    public long pendientes() {
        return sesion.actual().map(u -> repo.countByUsuarioIdAndLeidoFalseAndEstatus(u.getId(), 1)).orElse(0L);
    }

    /** Guarda la notificación en el sistema y, si el correo está configurado, también la envía por email. */
    @Transactional
    public void enviar(Usuario usuario, String titulo, String mensaje) {
        if (usuario == null) {
            return;
        }
        guardar(usuario, titulo, mensaje, TipoNotificacion.SISTEMA);
        JavaMailSender sender = mailSender.getIfAvailable();
        if (correoActivo && sender != null && usuario.getEmail() != null && !usuario.getEmail().isBlank()) {
            try {
                SimpleMailMessage mail = new SimpleMailMessage();
                mail.setFrom(remitente);
                mail.setTo(usuario.getEmail());
                mail.setSubject("[EventoITCH] " + titulo);
                mail.setText(mensaje);
                sender.send(mail);
                guardar(usuario, titulo, mensaje, TipoNotificacion.EMAIL);
            } catch (Exception e) {
                log.warn("No se pudo enviar el correo a {}: {}", usuario.getEmail(), e.getMessage());
            }
        }
    }

    /** Avisa a todos los inscritos (y en lista de espera) de un evento. */
    @Transactional
    public int notificarInscritos(Evento evento, String titulo, String mensaje) {
        List<Inscripcion> lista = inscripcionRepo.findByEventoIdAndEstatusAndEstadoIn(evento.getId(), 1,
                List.of(EstadoInscripcion.INSCRITO, EstadoInscripcion.EN_LISTA_ESPERA));
        for (Inscripcion i : lista) {
            enviar(i.getEstudiante(), titulo, mensaje);
        }
        return lista.size();
    }

    @Transactional
    public void marcarLeida(Long id) {
        Long yo = yo();
        repo.findById(id).filter(n -> n.getUsuario().getId().equals(yo)).ifPresent(n -> {
            n.setLeido(true);
            repo.save(n);
        });
    }

    @Transactional
    public void marcarTodasLeidas() {
        repo.marcarLeidasDeUsuario(yo());
    }

    private void guardar(Usuario usuario, String titulo, String mensaje, TipoNotificacion tipo) {
        Notificacion n = new Notificacion();
        n.setUsuario(usuario);
        n.setTitulo(titulo);
        n.setMensaje(mensaje);
        n.setTipo(tipo);
        n.setFechaEnvio(LocalDateTime.now(clock));
        n.setLeido(false);
        repo.save(n);
    }
}
