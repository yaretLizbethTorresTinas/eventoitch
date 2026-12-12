package mx.itch.eventoitch.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mx.itch.eventoitch.exception.RecursoNoEncontradoException;
import mx.itch.eventoitch.exception.ReglaNegocioException;
import mx.itch.eventoitch.model.Agenda;
import mx.itch.eventoitch.model.Asistencia;
import mx.itch.eventoitch.model.CodigoQr;
import mx.itch.eventoitch.model.EstadoDisponibilidad;
import mx.itch.eventoitch.model.EstadoEvento;
import mx.itch.eventoitch.model.EstadoInscripcion;
import mx.itch.eventoitch.model.Evento;
import mx.itch.eventoitch.model.Inscripcion;
import mx.itch.eventoitch.model.MetodoValidacion;
import mx.itch.eventoitch.repository.AgendaRepository;
import mx.itch.eventoitch.repository.AsistenciaRepository;
import mx.itch.eventoitch.repository.CodigoQrRepository;
import mx.itch.eventoitch.repository.Filtros;
import mx.itch.eventoitch.repository.InscripcionRepository;
import mx.itch.eventoitch.security.SesionActual;
import mx.itch.eventoitch.security.UsuarioActual;

/**
 * Escenario 5: registro de asistencia.
 *
 * Reglas del QR:
 *  - la firma del código debe ser válida y debe existir en la base de datos;
 *  - la inscripción debe estar vigente (INSCRITO) y el evento no cancelado;
 *  - solo es válido durante el periodo del evento: el día de una sesión y dentro de su horario
 *    (con una tolerancia antes del inicio) y antes de su fecha de expiración;
 *  - solo puede usarse una vez por día.
 */
@Service
public class AsistenciaService {

    private final AsistenciaRepository repo;
    private final CodigoQrRepository qrRepo;
    private final InscripcionRepository inscripcionRepo;
    private final AgendaRepository agendaRepo;
    private final QrService qrService;
    private final Clock clock;
    private final SesionActual sesion;

    @Value("${eventoitch.qr.tolerancia-minutos:30}")
    private long toleranciaMinutos;

    public AsistenciaService(AsistenciaRepository repo, CodigoQrRepository qrRepo,
            InscripcionRepository inscripcionRepo, AgendaRepository agendaRepo, QrService qrService, Clock clock,
            SesionActual sesion) {
        this.repo = repo;
        this.qrRepo = qrRepo;
        this.inscripcionRepo = inscripcionRepo;
        this.agendaRepo = agendaRepo;
        this.qrService = qrService;
        this.clock = clock;
        this.sesion = sesion;
    }

    private static final String SIN_PERMISO = "No cuentas con los permisos necesarios";

    /**
     * Organizador y docente ven la asistencia de todos y pueden buscar por nombre o número de control.
     * El estudiante ve solo la suya. El invitado no tiene esta consulta.
     */
    public List<Asistencia> listar(Long eventoId, LocalDate fecha, String q) {
        UsuarioActual yo = sesion.actual().orElseThrow(() -> new AccessDeniedException(SIN_PERMISO));
        if (yo.isInvitado()) {
            throw new AccessDeniedException(SIN_PERMISO);
        }
        boolean veTodo = yo.isOrganizador() || yo.isDocente();
        String patron = Filtros.contiene(q);

        // búsqueda con JPA (Specifications): se arma solo con los filtros que la persona usó
        Specification<Asistencia> spec = (a, query, cb) -> cb.equal(a.get("estatus"), 1);
        if (eventoId != null) {
            spec = spec.and((a, query, cb) -> cb.equal(a.get("evento").get("id"), eventoId));
        }
        if (!veTodo) { // el estudiante solo ve su propia asistencia
            spec = spec.and((a, query, cb) -> cb.equal(a.get("estudiante").get("id"), yo.getId()));
        }
        if (fecha != null) {
            LocalDateTime desde = fecha.atStartOfDay();
            LocalDateTime hasta = fecha.plusDays(1).atStartOfDay();
            spec = spec.and((a, query, cb) -> cb.and(
                    cb.greaterThanOrEqualTo(a.<LocalDateTime>get("fechaHoraEntrada"), desde),
                    cb.lessThan(a.<LocalDateTime>get("fechaHoraEntrada"), hasta)));
        }
        if (veTodo && patron != null) { // búsqueda por nombre o número de control
            spec = spec.and((a, query, cb) -> {
                var est = a.join("estudiante");
                return cb.or(cb.like(cb.lower(est.<String>get("nombre")), patron, Filtros.ESCAPE),
                        cb.like(cb.lower(est.<String>get("apellidos")), patron, Filtros.ESCAPE),
                        cb.like(cb.lower(est.<String>get("numeroControlRfc")), patron, Filtros.ESCAPE));
            });
        }
        return repo.findAll(spec, Sort.by(Sort.Direction.DESC, "fechaHoraEntrada"));
    }

    public List<Asistencia> recientes() {
        return repo.findTop10ByEstatusOrderByFechaHoraEntradaDesc(1);
    }

    @Transactional
    public Asistencia registrarPorQr(String codigo, Long eventoIdPuerta) {
        String c = codigo == null ? "" : codigo.trim();
        if (c.isEmpty()) {
            throw new ReglaNegocioException("Escanea o escribe el código QR");
        }
        if (!qrService.firmaValida(c)) {
            throw new ReglaNegocioException("Código QR inválido: no fue emitido por EventoITCH");
        }
        CodigoQr qr = qrRepo.findByCodigoHash(c).filter(CodigoQr::isActivo)
                .orElseThrow(() -> new ReglaNegocioException("El código QR no está registrado o fue reemplazado"));
        Inscripcion ins = qr.getInscripcion();
        if (eventoIdPuerta != null && !ins.getEvento().getId().equals(eventoIdPuerta)) {
            throw new ReglaNegocioException("Este QR pertenece a otro evento: " + ins.getEvento().getTitulo());
        }
        return registrar(ins, MetodoValidacion.QR, qr);
    }

    @Transactional
    public Asistencia registrarManual(Long inscripcionId) {
        exigirOrganizador();
        Inscripcion ins = inscripcionRepo.findById(inscripcionId).filter(Inscripcion::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Inscripción no encontrada"));
        return registrar(ins, MetodoValidacion.MANUAL, null);
    }

    @Transactional
    public void anular(Long id) {
        exigirOrganizador();
        Asistencia a = repo.findById(id).filter(Asistencia::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Asistencia no encontrada"));
        a.setEstatus(0);
        repo.save(a);
    }

    private void exigirOrganizador() {
        if (!sesion.esOrganizador()) {
            throw new AccessDeniedException(SIN_PERMISO);
        }
    }

    private Asistencia registrar(Inscripcion ins, MetodoValidacion metodo, CodigoQr qr) {
        Evento ev = ins.getEvento();
        LocalDateTime ahora = LocalDateTime.now(clock);
        LocalDate hoy = ahora.toLocalDate();

        if (!ins.isActivo() || ins.getEstado() != EstadoInscripcion.INSCRITO) {
            throw new ReglaNegocioException("La inscripción no está vigente (cancelada o en lista de espera)");
        }
        if (!ev.isActivo() || ev.getEstado() == EstadoEvento.CANCELADO) {
            throw new ReglaNegocioException("El evento \"" + ev.getTitulo() + "\" está cancelado");
        }
        if (ev.getEstado() == EstadoEvento.FINALIZADO) {
            throw new ReglaNegocioException("El evento \"" + ev.getTitulo() + "\" ya finalizó");
        }
        if (qr != null && qr.getFechaExpiracion() != null && ahora.isAfter(qr.getFechaExpiracion())) {
            throw new ReglaNegocioException("El código QR expiró: el evento ya terminó");
        }
        // Vigencia: solo durante una sesión del evento (con tolerancia antes de iniciar)
        List<Agenda> sesionesHoy = agendaRepo.findByEventoIdAndFechaAndEstatusAndEstadoDisponibilidad(ev.getId(), hoy,
                1, EstadoDisponibilidad.RESERVADO);
        boolean enHorario = sesionesHoy.stream().anyMatch(a -> !ahora.isBefore(a.getInicio().minusMinutes(toleranciaMinutos))
                && !ahora.isAfter(a.getFin()));
        if (!enHorario) {
            throw new ReglaNegocioException(sesionesHoy.isEmpty()
                    ? "Hoy no hay sesión de \"" + ev.getTitulo() + "\": el código solo es válido durante el evento"
                    : "Fuera de horario: el código solo es válido durante la sesión de \"" + ev.getTitulo() + "\"");
        }
        // Un solo uso por día
        if (repo.existsByInscripcionIdAndEstatusAndFechaHoraEntradaBetween(ins.getId(), 1, hoy.atStartOfDay(),
                hoy.plusDays(1).atStartOfDay())) {
            throw new ReglaNegocioException("Este acceso ya se registró hoy. El código solo se usa una vez por día");
        }

        Asistencia a = new Asistencia();
        a.setInscripcion(ins);
        a.setEvento(ev);
        a.setEstudiante(ins.getEstudiante());
        a.setFechaHoraEntrada(ahora);
        a.setMetodoValidacion(metodo);
        a.setAsistio(true);
        repo.save(a);
        if (qr != null) {
            qr.setFueUsado(true);
            qrRepo.save(qr);
        }
        return a;
    }
}
