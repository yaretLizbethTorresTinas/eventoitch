package mx.itch.eventoitch.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mx.itch.eventoitch.dto.InscripcionForm;
import mx.itch.eventoitch.exception.RecursoNoEncontradoException;
import mx.itch.eventoitch.exception.ReglaNegocioException;
import mx.itch.eventoitch.model.EstadoInscripcion;
import mx.itch.eventoitch.model.Evento;
import mx.itch.eventoitch.model.Inscripcion;
import mx.itch.eventoitch.model.TipoUsuario;
import mx.itch.eventoitch.model.Usuario;
import mx.itch.eventoitch.repository.EventoRepository;
import mx.itch.eventoitch.repository.InscripcionRepository;
import mx.itch.eventoitch.repository.UsuarioRepository;
import mx.itch.eventoitch.security.SesionActual;
import mx.itch.eventoitch.security.UsuarioActual;

@Service
public class InscripcionService {

    private final InscripcionRepository repo;
    private final EventoRepository eventoRepo;
    private final UsuarioRepository usuarioRepo;
    private final QrService qrService;
    private final NotificacionService notificacionService;
    private final Clock clock;
    private final SesionActual sesion;

    public InscripcionService(InscripcionRepository repo, EventoRepository eventoRepo, UsuarioRepository usuarioRepo,
            QrService qrService, NotificacionService notificacionService, Clock clock, SesionActual sesion) {
        this.repo = repo;
        this.eventoRepo = eventoRepo;
        this.usuarioRepo = usuarioRepo;
        this.qrService = qrService;
        this.notificacionService = notificacionService;
        this.clock = clock;
        this.sesion = sesion;
    }

    private static final String SIN_PERMISO = "No cuentas con los permisos necesarios";

    /** El organizador ve todas las inscripciones; los demás, únicamente las suyas. */
    public List<Inscripcion> listar(Long eventoId) {
        if (sesion.esOrganizador()) {
            return eventoId == null ? repo.findByEstatusOrderByFechaInscripcionDesc(1)
                    : repo.findByEventoIdAndEstatusOrderByFechaInscripcionAsc(eventoId, 1);
        }
        Long yo = sesion.actual().map(UsuarioActual::getId).orElse(-1L);
        return eventoId == null ? repo.findByEstudianteIdAndEstatusOrderByFechaInscripcionDesc(yo, 1)
                : repo.findByEventoIdAndEstudianteIdAndEstatusOrderByFechaInscripcionAsc(eventoId, yo, 1);
    }

    /** Obtiene una inscripción sin comprobar de quién es (uso interno del organizador). */
    public Inscripcion obtener(Long id) {
        return repo.findById(id).filter(Inscripcion::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Inscripción no encontrada"));
    }

    /** Solo el organizador o la propia persona inscrita pueden consultar una inscripción. */
    public Inscripcion obtenerConAcceso(Long id) {
        Inscripcion i = obtener(id);
        if (!sesion.esOrganizador() && !esSuya(i)) {
            throw new AccessDeniedException(SIN_PERMISO);
        }
        return i;
    }

    public boolean esSuya(Inscripcion i) {
        return sesion.actual().map(UsuarioActual::getId).filter(id -> id.equals(i.getEstudiante().getId())).isPresent();
    }

    /** Personas que el organizador puede inscribir: estudiantes, docentes e invitados. */
    public List<Usuario> personas() {
        return usuarioRepo.findByTipoUsuarioInAndEstatusOrderByNombreAsc(
                List.of(TipoUsuario.ESTUDIANTE, TipoUsuario.DOCENTE, TipoUsuario.INVITADO), 1);
    }

    /** Lugares ocupados por evento (para mostrar el cupo en el formulario). */
    public Map<Long, Long> ocupados(List<Evento> eventos) {
        Map<Long, Long> mapa = new HashMap<>();
        for (Evento e : eventos) {
            mapa.put(e.getId(), repo.countByEventoIdAndEstadoAndEstatus(e.getId(), EstadoInscripcion.INSCRITO, 1));
        }
        return mapa;
    }

    /**
     * Escenario 2: valida que el evento exista, esté disponible y tenga lugares.
     * Sin lugares, la persona entra a la lista de espera.
     */
    @Transactional
    public Inscripcion inscribir(InscripcionForm f) {
        if (!sesion.esOrganizador()) {
            throw new AccessDeniedException(SIN_PERMISO);
        }
        Evento evento = eventoRepo.findById(f.getEventoId()).filter(Evento::isActivo)
                .orElseThrow(() -> new ReglaNegocioException("eventoId", "El evento seleccionado no existe"));
        Usuario persona = usuarioRepo.findById(f.getEstudianteId())
                .filter(u -> u.isActivo() && u.getTipoUsuario() != TipoUsuario.ADMINISTRADOR
                        && u.getTipoUsuario() != TipoUsuario.ORGANIZADOR)
                .orElseThrow(() -> new ReglaNegocioException("estudianteId",
                        "La persona no existe, está inactiva o no puede inscribirse"));
        return registrar(evento, persona, "estudianteId");
    }

    /** Auto-inscripción: solo los estudiantes. Docentes e invitados los inscribe el organizador. */
    @Transactional
    public Inscripcion inscribirme(Long eventoId) {
        UsuarioActual yo = sesion.actual().filter(UsuarioActual::isPuedeAutoinscribirse)
                .orElseThrow(() -> new AccessDeniedException(SIN_PERMISO));
        Evento evento = eventoRepo.findById(eventoId).filter(Evento::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Evento no encontrado"));
        Usuario persona = usuarioRepo.findById(yo.getId()).filter(Usuario::isActivo)
                .orElseThrow(() -> new AccessDeniedException(SIN_PERMISO));
        return registrar(evento, persona, null);
    }

    /** El invitado solicita su inscripción; el organizador del evento la autoriza o la rechaza. */
    @Transactional
    public Inscripcion solicitar(Long eventoId) {
        UsuarioActual yo = sesion.actual().filter(UsuarioActual::isPuedeSolicitar)
                .orElseThrow(() -> new AccessDeniedException(SIN_PERMISO));
        Evento evento = eventoRepo.findById(eventoId).filter(Evento::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Evento no encontrado"));
        Usuario persona = usuarioRepo.findById(yo.getId()).filter(Usuario::isActivo)
                .orElseThrow(() -> new AccessDeniedException(SIN_PERMISO));
        LocalDateTime ahora = LocalDateTime.now(clock);
        if (!evento.isAbierto() || evento.proximaSesion(ahora) == null) {
            throw new ReglaNegocioException("El evento no está disponible para solicitar inscripción");
        }
        Optional<Inscripcion> existente = repo.findByEventoIdAndEstudianteId(evento.getId(), persona.getId());
        Inscripcion i = existente.orElseGet(Inscripcion::new);
        if (existente.isPresent() && i.isActivo() && i.getEstado() != EstadoInscripcion.CANCELADO
                && i.getEstado() != EstadoInscripcion.RECHAZADA) {
            throw new ReglaNegocioException(i.getEstado() == EstadoInscripcion.SOLICITADA
                    ? "Ya enviaste tu solicitud; espera la respuesta del organizador"
                    : "Ya estás inscrito en este evento");
        }
        i.setEvento(evento);
        i.setEstudiante(persona);
        i.setEstatus(1);
        i.setEstado(EstadoInscripcion.SOLICITADA);
        i.setFechaInscripcion(ahora);
        repo.save(i);
        notificacionService.enviar(evento.getOrganizador(), "Solicitud de inscripción: " + evento.getTitulo(),
                persona.getNombreCompleto() + " (invitado) solicitó inscribirse en \"" + evento.getTitulo()
                        + "\". Revísala en Inscripciones.");
        return i;
    }

    /** El organizador autoriza la solicitud: se inscribe (o entra a lista de espera si no hay cupo). */
    @Transactional
    public Inscripcion autorizar(Long id) {
        if (!sesion.esOrganizador()) {
            throw new AccessDeniedException(SIN_PERMISO);
        }
        Inscripcion i = obtener(id);
        if (i.getEstado() != EstadoInscripcion.SOLICITADA) {
            throw new ReglaNegocioException("Esa inscripción no es una solicitud pendiente");
        }
        return registrar(i.getEvento(), i.getEstudiante(), "estudianteId");
    }

    @Transactional
    public void rechazar(Long id) {
        if (!sesion.esOrganizador()) {
            throw new AccessDeniedException(SIN_PERMISO);
        }
        Inscripcion i = obtener(id);
        if (i.getEstado() != EstadoInscripcion.SOLICITADA) {
            throw new ReglaNegocioException("Esa inscripción no es una solicitud pendiente");
        }
        i.setEstado(EstadoInscripcion.RECHAZADA);
        repo.save(i);
        notificacionService.enviar(i.getEstudiante(), "Solicitud rechazada: " + i.getEvento().getTitulo(),
                "El organizador no autorizó tu inscripción en \"" + i.getEvento().getTitulo() + "\".");
    }

    private Inscripcion registrar(Evento evento, Usuario estudiante, String campo) {
        LocalDateTime ahora = LocalDateTime.now(clock);
        if (!evento.isAbierto()) {
            throw error(campo == null ? null : "eventoId", "El evento no está disponible para inscripciones ("
                    + evento.getEstado().getEtiqueta().toLowerCase() + ")");
        }
        if (evento.proximaSesion(ahora) == null) {
            throw error(campo == null ? null : "eventoId", "El evento ya no tiene fechas disponibles");
        }

        Optional<Inscripcion> existente = repo.findByEventoIdAndEstudianteId(evento.getId(), estudiante.getId());
        Inscripcion i;
        if (existente.isPresent()) {
            i = existente.get();
            if (i.isActivo() && (i.getEstado() == EstadoInscripcion.INSCRITO
                    || i.getEstado() == EstadoInscripcion.EN_LISTA_ESPERA)) {
                throw error(campo, (campo == null ? "Ya estás " : "La persona ya está ")
                        + (i.getEstado() == EstadoInscripcion.INSCRITO ? "inscrita" : "en la lista de espera")
                        + " en este evento");
            }
            i.setEstatus(1); // reactivación (cancelada antes o de una edición anterior)
        } else {
            i = new Inscripcion();
            i.setEvento(evento);
            i.setEstudiante(estudiante);
        }
        long ocupados = repo.countByEventoIdAndEstadoAndEstatus(evento.getId(), EstadoInscripcion.INSCRITO, 1);
        boolean hayLugar = ocupados < evento.getCupoMaximo();
        i.setEstado(hayLugar ? EstadoInscripcion.INSCRITO : EstadoInscripcion.EN_LISTA_ESPERA);
        i.setFechaInscripcion(ahora);
        repo.save(i);

        if (hayLugar) {
            qrService.generar(i);
            notificacionService.enviar(estudiante, "Inscripción confirmada: " + evento.getTitulo(),
                    "Quedaste inscrito en \"" + evento.getTitulo() + "\". Presenta tu código QR en la entrada.");
        } else {
            notificacionService.enviar(estudiante, "Lista de espera: " + evento.getTitulo(),
                    "El evento \"" + evento.getTitulo() + "\" alcanzó su cupo. Estás en lista de espera y te "
                            + "avisaremos si se libera un lugar.");
        }
        return i;
    }

    @Transactional
    public void cancelar(Long id) {
        if (!sesion.esOrganizador()) {
            throw new AccessDeniedException(SIN_PERMISO);
        }
        Inscripcion i = obtener(id);
        if (i.getEstado() == EstadoInscripcion.CANCELADO) {
            throw new ReglaNegocioException("La inscripción ya está cancelada");
        }
        if (!i.getEvento().isAbierto()) {
            throw new ReglaNegocioException("El evento ya está cancelado o finalizado");
        }
        boolean teniaLugar = i.getEstado() == EstadoInscripcion.INSCRITO;
        i.setEstado(EstadoInscripcion.CANCELADO);
        repo.save(i);
        notificacionService.enviar(i.getEstudiante(), "Inscripción cancelada: " + i.getEvento().getTitulo(),
                "Tu inscripción al evento \"" + i.getEvento().getTitulo() + "\" fue cancelada.");
        if (teniaLugar) {
            promoverSiguiente(i.getEvento());
        }
    }

    private ReglaNegocioException error(String campo, String mensaje) {
        return campo == null ? new ReglaNegocioException(mensaje) : new ReglaNegocioException(campo, mensaje);
    }

    /** Si se libera un lugar, pasa al primero de la lista de espera. */
    private void promoverSiguiente(Evento evento) {
        List<Inscripcion> espera = repo.findByEventoIdAndEstadoAndEstatusOrderByFechaInscripcionAsc(evento.getId(),
                EstadoInscripcion.EN_LISTA_ESPERA, 1);
        long ocupados = repo.countByEventoIdAndEstadoAndEstatus(evento.getId(), EstadoInscripcion.INSCRITO, 1);
        if (espera.isEmpty() || ocupados >= evento.getCupoMaximo()) {
            return;
        }
        Inscripcion siguiente = espera.get(0);
        siguiente.setEstado(EstadoInscripcion.INSCRITO);
        repo.save(siguiente);
        qrService.generar(siguiente);
        notificacionService.enviar(siguiente.getEstudiante(), "¡Se liberó un lugar! " + evento.getTitulo(),
                "Ya estás inscrito en \"" + evento.getTitulo() + "\". Consulta tu código QR en la plataforma.");
    }
}
